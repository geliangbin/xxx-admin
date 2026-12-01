package com.nexloko.lkl.module.hotel.service.sectorpassword;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.common.biz.system.logger.OperateLogRequestContext;
import com.nexloko.lkl.framework.common.exception.ErrorCode;
import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.nexloko.lkl.module.hotel.controller.admin.writecard.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.sectorpassword.CardSectorPasswordLogDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.writecard.WriteCardDO;
import com.nexloko.lkl.module.hotel.dal.mysql.sectorpassword.CardSectorPasswordLogMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.writecard.WriteCardMapper;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;
import com.nexloko.lkl.module.hotel.util.CardWriteConfigUtil;
import com.nexloko.lkl.module.system.api.user.AdminUserApi;
import com.nexloko.lkl.module.system.api.user.dto.AdminUserRespDTO;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import com.nexloko.lkl.module.hotel.dal.dataobject.sectorpassword.SingleCardPasswordConfigDO;
import com.nexloko.lkl.module.hotel.dal.mysql.sectorpassword.SingleCardPasswordConfigMapper;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.time.LocalDateTime;

/** Tracks store defaults, per-card targets and individually evidenced physical sector changes. */
@Service
public class CardSectorPasswordService {
    static final String LATEST_MODE = "LATEST";
    private static final String AUTO_WRITE = "CARD_AUTO_KEY_A";
    private static final String CONFIG_WRITE = "CARD_CONFIG_KEY_A";
    private static final String MANUAL_WRITE = "CARD_MANUAL_KEY_A";
    private static final String HISTORY_WRITE = "CARD_HISTORY_KEY_A";
    private static final List<String> PHYSICAL_SOURCES = Arrays.asList("CARD_KEY_A", AUTO_WRITE, CONFIG_WRITE, MANUAL_WRITE, HISTORY_WRITE, "CARD_VERIFY");

    @Resource private SingleCardPasswordConfigMapper cardConfigMapper;
    @Resource private StoreMapper storeMapper;
    @Resource private CardSectorPasswordPermission passwordPermission;
    @Resource private WriteCardMapper writeCardMapper;
    @Resource private CardSectorPasswordLogMapper cardSectorPasswordLogMapper;
    @Resource private UserStoreService userStoreService;
    @Resource private AdminUserApi adminUserApi;
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int CARD_DATA_SECTOR = 5;
    private static final int SWIPE_LOG_SECTOR = 6;
    private static final int MAX_CANDIDATE_KEYS = 64;
    private static final int HISTORY_ROW_BUDGET = 500;
    private static final String STRICT_EVIDENCE = "STRICT_CRC_V1";
    private static final String LEGACY_EVIDENCE = "LEGACY_READBACK_V1";
    @org.springframework.beans.factory.annotation.Value("${lkl.card-sector-password.legacy-readback-macs:F42D38117343}")
    private String legacyReadbackMacs = "F42D38117343";

    public void requireStoreAccess(Long storeId) {
        if (storeId == null || !userStoreService.hasStorePermission(storeId)) {
            throw failure(1, "无权访问该门店");
        }
    }

    // All card-key writers lock the store before inspecting history. READ_COMMITTED lets a waiting
    // writer see the preceding commit even if the permission check already read from the database.
    public StoreDO lockStore(Long storeId) {
        StoreDO store = lockCardStore(storeId);
        CardWriteConfigUtil.resolveCardSectorPwd(store);
        return store;
    }

    StoreDO lockCardStore(Long storeId) {
        requireStoreAccess(storeId);
        StoreDO store = storeMapper.selectCardConfigForUpdate(storeId);
        if (store == null) throw failure(2, "门店不存在");
        return store;
    }

    private StoreDO getAccessibleStore(Long storeId) {
        requireStoreAccess(storeId);
        StoreDO store = storeMapper.selectById(storeId);
        if (store == null) throw failure(2, "门店不存在");
        return store;
    }

    public WriteCardSectorPasswordConfigRespVO getUnifiedConfig(Long storeId) {
        StoreDO store = getAccessibleStore(storeId);
        WriteCardSectorPasswordConfigRespVO config = new WriteCardSectorPasswordConfigRespVO();
        config.setStoreId(store.getId());
        config.setCardSector(CardWriteConfigUtil.resolveCardSector(store));
        config.setCardSectorPwd(CardWriteConfigUtil.resolveCardSectorPwd(store));
        return config;
    }

    private LambdaQueryWrapper<SingleCardPasswordConfigDO> cardConfigs(Long storeId, String uid) {
        return new LambdaQueryWrapper<SingleCardPasswordConfigDO>()
                .eq(SingleCardPasswordConfigDO::getStoreId, storeId)
                .eq(uid != null, SingleCardPasswordConfigDO::getCardNumber, uid)
                .orderByDesc(SingleCardPasswordConfigDO::getId);
    }

    SingleCardPasswordConfigDO latestConfig(Long storeId, String uid) {
        return cardConfigMapper.selectOne(cardConfigs(storeId, uid).last("LIMIT 1"));
    }

    CardSectorPasswordLogDO latestPhysicalOperation(Long storeId, String uid, int sector) {
        return cardSectorPasswordLogMapper.selectOne(new LambdaQueryWrapper<CardSectorPasswordLogDO>()
                .eq(CardSectorPasswordLogDO::getStoreId, storeId)
                .eq(CardSectorPasswordLogDO::getCardNumber, uid)
                .eq(CardSectorPasswordLogDO::getSector, sector)
                .in(CardSectorPasswordLogDO::getSource, PHYSICAL_SOURCES)
                .orderByDesc(CardSectorPasswordLogDO::getId).last("LIMIT 1"));
    }

    public WriteCardSectorPasswordConfigRespVO getCardConfig(Long storeId, String cardNumber) {
        StoreDO store = getAccessibleStore(storeId);
        String uid = requireCardUid(cardNumber);
        WriteCardSectorPasswordConfigRespVO result = new WriteCardSectorPasswordConfigRespVO();
        result.setStoreId(storeId);
        result.setCardNumber(uid);
        result.setCardSector(requirePhysicalCardSector(store, CARD_DATA_SECTOR));
        SingleCardPasswordConfigDO latest = latestConfig(storeId, uid);
        if (latest != null) {
            result.setCardSectorPwd(latest.getNewPassword());
            result.setConfigId(latest.getId());
        }
        return result;
    }

    public PageResult<SingleCardPasswordConfigDO> getCardConfigPage(WriteCardPasswordLogPageReqVO req) {
        requireStoreAccess(req.getStoreId());
        String uid = req.getCardNumber() == null ? null : requireCardUid(req.getCardNumber());
        return cardConfigMapper.selectPage(req, cardConfigs(req.getStoreId(), uid));
    }

    /** Used by existing issuance/read paths after the caller has resolved the authorized store. */
    public String resolveAppliedPassword(StoreDO store, String cardNumber, int sector) {
        String fallback = CardWriteConfigUtil.resolveCardSectorPwd(store);
        String uid = cardNumber == null ? "" : cardNumber.trim().toUpperCase(Locale.ROOT);
        if (store == null || store.getId() == null || !uid.matches("[0-9A-F]{12}")
                || "000000000000".equals(uid) || "FFFFFFFFFFFF".equals(uid)) return fallback;
        CardSectorPasswordLogDO confirmed = cardSectorPasswordLogMapper.selectOne(
                new LambdaQueryWrapper<CardSectorPasswordLogDO>()
                        .select(CardSectorPasswordLogDO::getNewPassword)
                        .eq(CardSectorPasswordLogDO::getStoreId, store.getId())
                        .eq(CardSectorPasswordLogDO::getCardNumber, uid)
                        .eq(CardSectorPasswordLogDO::getSector, sector)
                        .in(CardSectorPasswordLogDO::getSource, PHYSICAL_SOURCES)
                        .in(CardSectorPasswordLogDO::getStatus, "SUCCESS", "SUCCESS_STALE_CONFIG")
                        .orderByDesc(CardSectorPasswordLogDO::getId).last("LIMIT 1"));
        return confirmed == null ? fallback : CardWriteConfigUtil.normalizeSectorPwd(confirmed.getNewPassword());
    }

    @Transactional(readOnly = true)
    public WriteCardPasswordReadContextRespVO readContext(Long storeId, String cardNumber) {
        return readContext(storeId, cardNumber, CARD_DATA_SECTOR);
    }

    /**
     * Return only keys already known to this store. The reader must authenticate each candidate
     * with A20203 against the same UID before reporting a current password. The 48-byte USB
     * payload is card data, never a readable KeyA. Failed/unknown/pending operations are retained
     * because a lost reply may still follow a physical change.
     */
    @Transactional(readOnly = true)
    public WriteCardPasswordReadContextRespVO readContext(Long storeId, String cardNumber, Integer requestedSector) {
        return readContext(storeId, cardNumber, requestedSector, false);
    }

    @Transactional(readOnly = true)
    public WriteCardPasswordReadContextRespVO readContext(Long storeId, String cardNumber, Integer requestedSector,
                                                         boolean latestOnly) {
        StoreDO store = getAccessibleStore(storeId);
        int sector = requirePhysicalCardSector(store, requestedSector);
        String cardUid = cardNumber == null || cardNumber.trim().isEmpty() ? null : requireCardUid(cardNumber);
        if (latestOnly && cardUid == null) throw failure(4, "请先读取要更新的卡号");
        SingleCardPasswordConfigDO latest = null;
        if (cardUid != null) {
            LambdaQueryWrapper<SingleCardPasswordConfigDO> query = cardConfigs(storeId, cardUid);
            if (latestOnly) query.select(SingleCardPasswordConfigDO::getId, SingleCardPasswordConfigDO::getNewPassword);
            latest = cardConfigMapper.selectOne(query.last("LIMIT 1"));
        }
        WriteCardPasswordReadContextRespVO result = new WriteCardPasswordReadContextRespVO();
        result.setStoreId(storeId);
        result.setSector(sector);
        result.setCardNumber(cardUid);
        if (latest != null) {
            result.setNewPassword(latest.getNewPassword());
            result.setConfigId(latest.getId());
        }
        if (latestOnly) {
            result.setLatestConfigOnly(true);
            result.setHistoryTruncated(false);
            result.setNeedsTargetVerification(latest != null);
            result.setCandidatePasswords(latest == null ? java.util.Collections.emptyList()
                    : java.util.Collections.singletonList(latest.getNewPassword()));
            return result;
        }
        if (cardUid != null) {
            CardSectorPasswordLogDO operation = latestPhysicalOperation(storeId, cardUid, sector);
            boolean active = false;
            boolean confirmed = false;
            if (operation != null) {
                active = "PENDING".equals(operation.getStatus()) && operation.getCreateTime() != null
                        && operation.getCreateTime().isAfter(LocalDateTime.now().minusMinutes(10));
                confirmed = ("SUCCESS".equals(operation.getStatus()) || "SUCCESS_STALE_CONFIG".equals(operation.getStatus()))
                        && latest != null && latest.getNewPassword().equals(operation.getNewPassword());
            }
            result.setNeedsTargetVerification(latest != null && !active && !confirmed);
        }
        Set<String> passwords = new LinkedHashSet<>();
        if (latest != null) passwords.add(latest.getNewPassword());
        passwords.add(CardWriteConfigUtil.resolveCardSectorPwd(store));
        addCandidate(passwords, store.getPreCardSectorPwd());
        passwords.add(CardWriteConfigUtil.DEFAULT_CARD_SECTOR_PWD);
        boolean truncated = false;
        int remainingRows = HISTORY_ROW_BUDGET;
        if (cardUid != null) {
            int cardLimit = HISTORY_ROW_BUDGET / 2;
            List<CardSectorPasswordLogDO> cardHistory = cardSectorPasswordLogMapper.selectList(
                    new LambdaQueryWrapper<CardSectorPasswordLogDO>()
                            .select(CardSectorPasswordLogDO::getNewPassword, CardSectorPasswordLogDO::getOldPassword)
                            .eq(CardSectorPasswordLogDO::getStoreId, storeId)
                            .eq(CardSectorPasswordLogDO::getSector, sector)
                            .eq(CardSectorPasswordLogDO::getCardNumber, cardUid)
                            .in(CardSectorPasswordLogDO::getSource, PHYSICAL_SOURCES)
                            .orderByDesc(CardSectorPasswordLogDO::getId).last("LIMIT " + (cardLimit + 1)));
            truncated |= addHistoryCandidates(passwords, cardHistory, cardLimit);
            remainingRows -= Math.min(cardHistory.size(), cardLimit);
            List<SingleCardPasswordConfigDO> versions = cardConfigMapper.selectList(cardConfigs(storeId, cardUid)
                    .last("LIMIT " + (MAX_CANDIDATE_KEYS + 1)));
            for (SingleCardPasswordConfigDO version : versions) {
                truncated |= addCandidate(passwords, version.getNewPassword());
            }
            truncated |= versions.size() > MAX_CANDIDATE_KEYS;
        }
        // The store password is shared by both sectors; configuration history applies to both.
        LambdaQueryWrapper<CardSectorPasswordLogDO> query = new LambdaQueryWrapper<CardSectorPasswordLogDO>()
                .select(CardSectorPasswordLogDO::getNewPassword, CardSectorPasswordLogDO::getOldPassword)
                .eq(CardSectorPasswordLogDO::getStoreId, storeId)
                .in(CardSectorPasswordLogDO::getSource, "STORE_CONFIG", "STORE_CARD_CONFIG", "READER_CONFIG")
                .orderByDesc(CardSectorPasswordLogDO::getId);
        List<CardSectorPasswordLogDO> storeHistory = cardSectorPasswordLogMapper.selectList(query.last("LIMIT " + (remainingRows + 1)));
        truncated |= addHistoryCandidates(passwords, storeHistory, remainingRows);
        result.setCandidatePasswords(new ArrayList<>(passwords));
        result.setHistoryTruncated(truncated);
        return result;
    }

    /** One prior credential for this exact sector. A pending/ambiguous result must never start another write. */
    private static String transitionKey(SingleCardPasswordConfigDO config, CardSectorPasswordLogDO operation) {
        String old;
        if (operation == null) {
            old = config.getOldPassword();
        } else if ("SUCCESS".equals(operation.getStatus()) || "SUCCESS_STALE_CONFIG".equals(operation.getStatus())) {
            old = operation.getNewPassword();
        } else if (AUTO_WRITE.equals(operation.getSource()) && "CANCELLED".equals(operation.getStatus())) {
            // No physical command was dispatched. The next session must still authenticate the old key.
            old = operation.getOldPassword();
        } else if ("FAILED".equals(operation.getStatus()) && AUTO_WRITE.equals(operation.getSource())
                && configVersionDigest(config).equals(operation.getTargetDigest())) {
            // A definitive rejection of this version's write permits retry with that same credential only.
            old = operation.getOldPassword();
        } else {
            if ("PENDING".equals(operation.getStatus()) && (operation.getCreateTime() == null
                    || operation.getCreateTime().isAfter(LocalDateTime.now().minusMinutes(10)))) {
                throw failure(4, "该扇区正在改密，请先完成结果回传");
            }
            if ("UNKNOWN".equals(operation.getStatus()) || "PENDING".equals(operation.getStatus())) {
                throw failure(4, "上次改密结果待核对，请先确认该扇区的写入结果");
            }
            return null;
        }
        return old != null && old.matches("(?i)[0-9a-f]{12}") ? old.toUpperCase(Locale.ROOT) : null;
    }

    private static String configVersionDigest(SingleCardPasswordConfigDO config) {
        return digest(config.getId() + ":" + config.getNewPassword());
    }

    private static boolean addHistoryCandidates(Set<String> passwords, List<CardSectorPasswordLogDO> history, int rowLimit) {
        boolean truncated = history.size() > rowLimit;
        for (int i = 0; i < Math.min(history.size(), rowLimit); i++) {
            CardSectorPasswordLogDO entry = history.get(i);
            truncated |= addCandidate(passwords, entry.getNewPassword());
            truncated |= addCandidate(passwords, entry.getOldPassword());
        }
        return truncated;
    }

    /** Skip missing/malformed historical data rather than turning an unknown key into a default. */
    private static boolean addCandidate(Set<String> passwords, String value) {
        String key = value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
        if ("FFFFFFFFFFFFFFFF".equals(key)) key = CardWriteConfigUtil.DEFAULT_CARD_SECTOR_PWD;
        if (!key.matches("[0-9A-F]{12}") || passwords.contains(key)) return false;
        if (passwords.size() >= MAX_CANDIDATE_KEYS) return true;
        passwords.add(key);
        return false;
    }

    static int requirePhysicalCardSector(StoreDO store, Integer requestedSector) {
        if (CardWriteConfigUtil.resolveCardSector(store) != CARD_DATA_SECTOR) {
            throw failure(10, "当前门店写卡扇区不是5，请先核对门店配置");
        }
        int sector = requestedSector == null ? CARD_DATA_SECTOR : requestedSector;
        if (sector != CARD_DATA_SECTOR && sector != SWIPE_LOG_SECTOR) {
            throw failure(10, "实体卡只支持读取和修改第5、6扇区密码");
        }
        return sector;
    }

    /** Called inside the store update transaction after holding its row lock. */
    @Transactional(rollbackFor = Exception.class)
    public void synchronizeStorePassword(StoreDO oldStore, String newPassword, Integer newSector, String source, Long readerId) {
        String password = CardWriteConfigUtil.normalizeSectorPwd(newPassword);
        boolean changed = !Objects.equals(CardWriteConfigUtil.resolveCardSectorPwd(oldStore), password);
        if (!changed) return;
        CardSectorPasswordLogDO entry = newEntry(oldStore.getId(), readerId, source);
        entry.setSector(newSector == null ? CardWriteConfigUtil.resolveCardSector(oldStore) : CardWriteConfigUtil.normalizeCardSector(newSector));
        entry.setOldPassword(CardWriteConfigUtil.resolveCardSectorPwd(oldStore));
        entry.setNewPassword(password);
        entry.setStatus("SUCCESS");
        entry.setMessage("门店统一扇区密码已更新，已制卡片需逐张更新第5、6扇区的KeyA");
        if (readerId != null) {
            WriteCardDO reader = writeCardMapper.selectByIdAndStoreId(readerId, oldStore.getId());
            if (reader != null) entry.setDeviceMac(reader.getDeviceMac());
        }
        cardSectorPasswordLogMapper.insert(entry);
        OperateLogRequestContext.describe("SUCCESS", "修改门店唯一扇区密码并记录修改历史（操作日志不含密码）");
    }

    /** 门店综合表单可以省略密码或回传原值，仅对实际改密校验按钮授权和并发版本。 */
    public void validateStorePasswordChange(StoreDO store, String newPassword, String expected) {
        if (newPassword == null) return;
        String current = CardWriteConfigUtil.resolveCardSectorPwd(store);
        if (current.equals(CardWriteConfigUtil.normalizeSectorPwd(newPassword))) return;
        if (!passwordPermission.canManageUnifiedPassword()) {
            throw new AccessDeniedException("当前账号无权修改门店统一扇区密码");
        }
        if (expected == null || !current.equals(CardWriteConfigUtil.normalizeSectorPwd(expected))) {
            throw failure(4, "门店扇区密码已被修改或缺少原配置，请刷新表单后重试");
        }
    }

    /**
     * 门店改密时保留旧密码：新旧密码不同才把旧密码写入 preCardSectorPwd；
     * 密码未变时不在 updateObj 中设置该字段，MyBatis-Plus updateById 不会更新该列，保持原值。
     * 统一供三个改密入口（门店综合修改 / 写卡配置修改 / 发卡器改密）调用。
     *
     * @param oldStore 改密前的门店（含旧密码）
     * @param updateObj 待写库的更新对象
     * @param newPassword 本次提交的新密码（未提交传 null，视为未改密）
     */
    public void applyPrePasswordIfChanged(StoreDO oldStore, StoreDO updateObj, String newPassword) {
        if (oldStore == null || updateObj == null || newPassword == null) {
            return;
        }
        String oldPwd = CardWriteConfigUtil.resolveCardSectorPwd(oldStore);
        String newPwd = CardWriteConfigUtil.normalizeSectorPwd(newPassword);
        if (!oldPwd.equals(newPwd)) {
            updateObj.setPreCardSectorPwd(oldPwd);
        }
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public void updateFromReader(WriteCardSectorPasswordReqVO req) {
        StoreDO store = lockStore(req.getStoreId());
        requirePhysicalCardSector(store, CARD_DATA_SECTOR);
        String uid = requireCardUid(req.getCardNumber());
        SingleCardPasswordConfigDO previous = latestConfig(store.getId(), uid);
        Long currentVersion = previous == null ? null : previous.getId();
        if (!Objects.equals(req.getExpectedConfigId(), currentVersion)) {
            throw failure(4, "该卡目标配置已变化，请刷新后重试");
        }
        String target = CardWriteConfigUtil.normalizeSectorPwd(req.getCardSectorPwd());
        if (previous != null && target.equals(previous.getNewPassword())) return;
        SingleCardPasswordConfigDO entry = new SingleCardPasswordConfigDO();
        entry.setStoreId(store.getId());
        entry.setCardNumber(uid);
        entry.setOldPassword(previous == null ? null : previous.getNewPassword());
        entry.setNewPassword(target);
        entry.setOperatorId(requireOperatorId());
        entry.setOperatorName(operatorName(entry.getOperatorId()));
        cardConfigMapper.insert(entry);
        OperateLogRequestContext.describe("SUCCESS", "保存单张卡片的扇区密码配置");
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public WriteCardPasswordPrepareRespVO prepare(WriteCardPasswordPrepareReqVO req) {
        boolean latestOnly = LATEST_MODE.equals(req.getTargetMode());
        StoreDO store = latestOnly ? lockCardStore(req.getStoreId()) : lockStore(req.getStoreId());
        int sector = requirePhysicalCardSector(store, req.getSector());
        WriteCardDO reader = resolveReader(req);
        String evidenceMode = normalizeEvidenceMode(req.getEvidenceMode());
        if (LEGACY_EVIDENCE.equals(evidenceMode) && !isLegacyReaderEnabled(reader.getDeviceMac())) {
            throw failure(11, "该已注册发卡器未启用兼容认证读回模式");
        }
        String cardNumber = requireCardUid(req.getCardNumber());
        String source;
        String newPassword;
        if (!latestOnly && (req.getOldPassword() == null || req.getOldPassword().trim().isEmpty())) {
            throw failure(4, "请提供本次改密的旧密码");
        }
        String oldPassword = latestOnly ? null : CardWriteConfigUtil.normalizeSectorPwd(req.getOldPassword());
        String versionDigest = null;
        if ("MANUAL".equals(req.getTargetMode())) {
            if (req.getConfigId() != null || req.getExpectedNewPassword() == null) {
                throw failure(4, "请明确输入本次手动目标密码");
            }
            source = MANUAL_WRITE;
            newPassword = CardWriteConfigUtil.normalizeSectorPwd(req.getExpectedNewPassword());
        } else {
            SingleCardPasswordConfigDO config = latestOnly || req.getConfigId() == null
                    ? latestConfig(store.getId(), cardNumber)
                    : cardConfigMapper.selectOne(cardConfigs(store.getId(), cardNumber)
                            .eq(SingleCardPasswordConfigDO::getId, req.getConfigId()));
            if (config == null) throw failure(4, "当前卡片没有对应的目标密码配置");
            newPassword = config.getNewPassword();
            source = req.getConfigId() == null ? CONFIG_WRITE : HISTORY_WRITE;
            if (req.getExpectedNewPassword() == null
                    || !newPassword.equals(CardWriteConfigUtil.normalizeSectorPwd(req.getExpectedNewPassword()))) {
                throw failure(4, "当前卡片目标密码已变化，请重新读卡后重试");
            }
            if (latestOnly) {
                if (req.getConfigId() == null || !req.getConfigId().equals(config.getId())) {
                    throw failure(4, "本卡配置版本已变化，请重新读卡");
                }
                oldPassword = transitionKey(config, latestPhysicalOperation(store.getId(), cardNumber, sector));
                if (oldPassword == null || oldPassword.equalsIgnoreCase(newPassword)) {
                    throw failure(14, "最新目标密码未通过认证，当前卡片没有可用于此扇区的已知旧密码");
                }
                if (req.getOldPassword() != null && !oldPassword.equalsIgnoreCase(req.getOldPassword())) {
                    throw failure(4, "本次提交的旧密码与当前扇区记录不符，请重新读卡");
                }
                source = AUTO_WRITE;
                versionDigest = configVersionDigest(config);
            }
        }
        if (oldPassword.equals(newPassword)) throw failure(9, "当前扇区已经使用目标密码");
        CardSectorPasswordLogDO active = cardSectorPasswordLogMapper.selectOne(new LambdaQueryWrapper<CardSectorPasswordLogDO>()
                .select(CardSectorPasswordLogDO::getId)
                .eq(CardSectorPasswordLogDO::getStoreId, store.getId())
                .eq(CardSectorPasswordLogDO::getCardNumber, cardNumber)
                .eq(CardSectorPasswordLogDO::getSector, sector)
                .eq(CardSectorPasswordLogDO::getStatus, "PENDING")
                .in(CardSectorPasswordLogDO::getSource, PHYSICAL_SOURCES)
                .ge(CardSectorPasswordLogDO::getCreateTime, LocalDateTime.now().minusMinutes(10))
                .last("LIMIT 1"));
        if (active != null) throw failure(4, "当前卡片的该扇区正在改密，请先提交回执或稍后重新读卡");
        String commandId = String.format(Locale.ROOT, "%08X", RANDOM.nextInt());
        CardSectorPasswordLogDO entry = newEntry(store.getId(), reader.getId(), source);
        entry.setDeviceMac(reader.getDeviceMac());
        entry.setOldPassword(oldPassword);
        entry.setNewPassword(newPassword);
        entry.setSector(sector);
        entry.setCardNumber(cardNumber);
        entry.setOperationId(UUID.randomUUID().toString());
        entry.setCommandId(commandId);
        entry.setEvidenceMode(evidenceMode);
        entry.setTargetDigest(versionDigest == null ? digest(newPassword) : versionDigest);
        entry.setStatus("PENDING");
        entry.setMessage("已生成改密参数，等待支持A203的本地驱动和实体卡回执");
        cardSectorPasswordLogMapper.insert(entry);
        WriteCardPasswordPrepareRespVO result = new WriteCardPasswordPrepareRespVO();
        result.setOperationId(entry.getOperationId());
        result.setCommandId(commandId);
        result.setEvidenceMode(evidenceMode);
        result.setOldReadCommandId(deriveReadCommandId(commandId, 0x40000000L));
        result.setNewReadCommandId(deriveReadCommandId(commandId, 0x80000000L));
        result.setSector(sector);
        result.setOldPassword(oldPassword);
        result.setNewPassword(newPassword);
        // Transport framing is handled by the selected driver profile; this logical body has no checksum.
        result.setCommandBodyHex("B2A20301" + commandId + String.format(Locale.ROOT, "%02X", sector)
                + oldPassword + newPassword);
        return result;
    }

    /** Validate device frame identity and checksum independently, then require the driver readback evidence. */
    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public WriteCardPasswordResultRespVO recordCardResult(WriteCardPasswordResultReqVO req) {
        StoreDO current = lockCardStore(req.getStoreId());
        CardSectorPasswordLogDO entry = cardSectorPasswordLogMapper.selectOperationForUpdate(req.getStoreId(), req.getOperationId());
        if (entry == null || !Arrays.asList("CARD_KEY_A", AUTO_WRITE, CONFIG_WRITE, HISTORY_WRITE, MANUAL_WRITE).contains(entry.getSource())) throw failure(5, "改密操作不存在，请重新发起");
        if (!Objects.equals(entry.getOperatorId(), SecurityFrameworkUtils.getLoginUserId())) {
            throw failure(1, "只能上报本人发起的改密操作");
        }
        String evidenceMode = normalizeEvidenceMode(entry.getEvidenceMode());
        if (!evidenceMode.equals(normalizeEvidenceMode(req.getEvidenceMode()))) {
            throw failure(12, "上报证据模式与本次准备操作不一致，禁止降级或覆盖");
        }
        if (Boolean.TRUE.equals(req.getCancelledBeforeDispatch())) {
            return cancelUndispatched(entry, req);
        }
        String response = normalizeFrame(req.getResponseHex());
        String issuerResponse = normalizeFrame(req.getIssuerResponseHex());
        String oldReadResponse = normalizeFrame(req.getOldPasswordReadResponseHex());
        String newReadResponse = normalizeFrame(req.getNewPasswordReadResponseHex());
        // Preserve the exact v1 strict digest so already completed strict operations remain idempotent.
        String evidenceDigest = STRICT_EVIDENCE.equals(evidenceMode)
                ? digest(response + ":" + Boolean.TRUE.equals(req.getDriverCrcVerified()) + ":" + Boolean.TRUE.equals(req.getNewPasswordReadVerified())
                        + ":" + req.getVerifiedCardUid() + ":" + req.getVerifiedSector())
                : digest(response + ":" + req.getDriverCrcVerified() + ":" + Boolean.TRUE.equals(req.getNewPasswordReadVerified())
                        + ":" + req.getVerifiedCardUid() + ":" + req.getVerifiedSector() + ":" + evidenceMode
                        + ":" + issuerResponse + ":" + oldReadResponse + ":" + newReadResponse);
        if (!"PENDING".equals(entry.getStatus())) {
            if (Objects.equals(evidenceDigest, entry.getResponseDigest())) return resultOf(entry);
            throw failure(6, "该改密操作已完成，不允许覆盖原结果；请重新发起");
        }
        boolean firmware10Readback = LEGACY_EVIDENCE.equals(evidenceMode) && issuerResponse.startsWith("600A", 28);
        String status = "UNKNOWN";
        String message;
        if (response.isEmpty()) {
            message = "驱动未返回实体卡回执；本次未确认卡片改密成功";
        } else if (!response.matches("[0-9A-F]{128}") || !response.startsWith("B3A203")) {
            message = "A203回执长度或命令类型错误，未确认改密成功";
        } else if (!response.substring(8, 16).equals(entry.getCommandId())) {
            message = "A203回执命令ID不匹配，未确认改密成功";
        } else if (LEGACY_EVIDENCE.equals(evidenceMode) && !hasValidLegacyIssuer(entry, issuerResponse)) {
            message = "兼容模式发卡器身份或固件档案不匹配，未确认改密成功";
        } else if (STRICT_EVIDENCE.equals(evidenceMode) && !hasValidUsbChecksum(response)) {
            message = "A203回执USB校验和无效，未确认改密成功";
        } else if (STRICT_EVIDENCE.equals(evidenceMode) && !Boolean.TRUE.equals(req.getDriverCrcVerified())) {
            message = "驱动未确认USB回执CRC有效，未确认改密成功";
        } else if (LEGACY_EVIDENCE.equals(evidenceMode) && !Boolean.FALSE.equals(req.getDriverCrcVerified())) {
            message = "兼容模式必须如实上报CRC规则未确认，未确认改密成功";
        } else if (firmware10Readback && !"01".equals(response.substring(6, 8))
                && (!hasValidLegacyRead(entry, oldReadResponse, 0x40000000L)
                    || !response.substring(28, 30).equals(String.format(Locale.ROOT, "%02X", entry.getSector()))
                    || namesDifferentCard(response.substring(16, 28), entry.getCardNumber())
                    || hasValidLegacyRead(entry, newReadResponse, 0x80000000L)
                    || Boolean.TRUE.equals(req.getNewPasswordReadVerified()))) {
            message = "A203失败回执和读回证据不一致，未确认实体卡改密结果";
        } else if (!"01".equals(response.substring(6, 8))) {
            status = "FAILED";
            message = "实体卡改密失败，设备结果码=" + response.substring(6, 8);
        } else if (!response.substring(16, 28).equals(entry.getCardNumber())
                || !response.substring(28, 30).equals(String.format(Locale.ROOT, "%02X", entry.getSector()))) {
            message = "A203成功回执卡UID或扇区不匹配，未确认改密成功";
        } else if (!Boolean.TRUE.equals(req.getNewPasswordReadVerified())
                || !entry.getCardNumber().equalsIgnoreCase(req.getVerifiedCardUid())
                || !Objects.equals(entry.getSector(), req.getVerifiedSector())) {
            message = "驱动未完成对同一张卡同一扇区的新密码认证读回，未确认改密成功";
        } else if (LEGACY_EVIDENCE.equals(evidenceMode)
                && !hasValidLegacyReads(entry, oldReadResponse, newReadResponse)) {
            message = "兼容模式旧新密码认证回包的命令ID、卡UID、扇区或48字节内容不一致，未确认改密成功";
        } else if (firmware10Readback
                && !response.regionMatches(30, oldReadResponse, 30, 96)) {
            message = "A203回执中的48字节卡内容与改密前后读回不一致，未确认改密成功";
        } else {
            status = "SUCCESS";
            message = LEGACY_EVIDENCE.equals(evidenceMode)
                    ? "兼容认证读回验证通过：同设备同卡同扇区、旧新密码认证及48字节内容保持；当前固件CRC规则未确认"
                    : "驱动确认USB CRC有效，A203回执匹配且新密码认证读回同一张卡同一扇区成功";
            boolean stale = false;
            if (AUTO_WRITE.equals(entry.getSource()) || CONFIG_WRITE.equals(entry.getSource())) {
                SingleCardPasswordConfigDO config = latestConfig(entry.getStoreId(), entry.getCardNumber());
                stale = config == null || !Objects.equals(entry.getTargetDigest(),
                        AUTO_WRITE.equals(entry.getSource()) ? configVersionDigest(config) : digest(config.getNewPassword()));
            } else if ("CARD_KEY_A".equals(entry.getSource())) {
                // A legacy operation started before the upgrade used the store default as its target.
                stale = !Objects.equals(entry.getTargetDigest(), digest(CardWriteConfigUtil.resolveCardSectorPwd(current)));
            }
            if (stale) {
                status = "SUCCESS_STALE_CONFIG";
                message = "实体卡已成功改密，期间目标配置已变化，请核对最新配置";
            }
        }
        entry.setStatus(status);
        entry.setMessage(message);
        entry.setResponseDigest(evidenceDigest);
        cardSectorPasswordLogMapper.updateById(entry);
        OperateLogRequestContext.describe(status, message);
        return resultOf(entry);
    }

    private WriteCardPasswordResultRespVO cancelUndispatched(CardSectorPasswordLogDO entry, WriteCardPasswordResultReqVO req) {
        if (!AUTO_WRITE.equals(entry.getSource()) || StrUtil.isNotBlank(req.getResponseHex())
                || StrUtil.isNotBlank(req.getIssuerResponseHex()) || StrUtil.isNotBlank(req.getOldPasswordReadResponseHex())
                || StrUtil.isNotBlank(req.getNewPasswordReadResponseHex()) || StrUtil.isNotBlank(req.getVerifiedCardUid())
                || req.getVerifiedSector() != null || Boolean.TRUE.equals(req.getDriverCrcVerified())
                || Boolean.TRUE.equals(req.getNewPasswordReadVerified())) {
            throw failure(6, "只有尚未发送给发卡器且无设备回执的自动改密才能取消");
        }
        String receipt = digest(entry.getOperationId() + ":CANCELLED_BEFORE_DISPATCH");
        if ("CANCELLED".equals(entry.getStatus()) && receipt.equals(entry.getResponseDigest())) return resultOf(entry);
        if (!"PENDING".equals(entry.getStatus()) || StrUtil.isNotBlank(entry.getResponseDigest())) {
            throw failure(6, "操作已有结果，不能取消");
        }
        entry.setStatus("CANCELLED");
        entry.setMessage("客户端在发送改密指令前已取消");
        entry.setResponseDigest(receipt);
        if (cardSectorPasswordLogMapper.updateById(entry) != 1) throw failure(8, "保存取消结果失败");
        OperateLogRequestContext.describe(entry.getStatus(), entry.getMessage());
        return resultOf(entry);
    }

    private WriteCardPasswordResultRespVO resultOf(CardSectorPasswordLogDO entry) {
        WriteCardPasswordResultRespVO result = new WriteCardPasswordResultRespVO();
        result.setEvidenceMode(normalizeEvidenceMode(entry.getEvidenceMode()));
        result.setStatus(entry.getStatus());
        result.setMessage(entry.getMessage());
        return result;
    }

    public PageResult<CardSectorPasswordLogDO> getLogPage(WriteCardPasswordLogPageReqVO req) {
        return logPage(req, false);
    }

    public PageResult<CardSectorPasswordLogDO> getCardResultPage(WriteCardPasswordLogPageReqVO req) {
        return logPage(req, true);
    }

    private PageResult<CardSectorPasswordLogDO> logPage(WriteCardPasswordLogPageReqVO req, boolean onlyPhysical) {
        requireStoreAccess(req.getStoreId());
        LambdaQueryWrapper<CardSectorPasswordLogDO> query = new LambdaQueryWrapper<CardSectorPasswordLogDO>()
                .eq(CardSectorPasswordLogDO::getStoreId, req.getStoreId())
                .eq(req.getSource() != null && !req.getSource().isEmpty(), CardSectorPasswordLogDO::getSource, req.getSource())
                .eq(req.getOperatorId() != null, CardSectorPasswordLogDO::getOperatorId, req.getOperatorId())
                .like(req.getOperatorName() != null && !req.getOperatorName().trim().isEmpty(), CardSectorPasswordLogDO::getOperatorName, req.getOperatorName())
                .orderByDesc(CardSectorPasswordLogDO::getId);
        if (onlyPhysical) {
            query.in(CardSectorPasswordLogDO::getSource, PHYSICAL_SOURCES);
            if (req.getCardNumber() != null) query.eq(CardSectorPasswordLogDO::getCardNumber, requireCardUid(req.getCardNumber()));
        } else {
            // Retain the store audit view, including its existing legacy physical records.
            query.notIn(CardSectorPasswordLogDO::getSource, AUTO_WRITE, CONFIG_WRITE, HISTORY_WRITE, MANUAL_WRITE, "CARD_VERIFY", "CARD_VERIFY_PROBE");
        }
        // Match the displayed timeout state when filtering for UNKNOWN/PENDING.
        LocalDateTime cutoff = LocalDateTime.now().minusMinutes(10);
        if ("UNKNOWN".equals(req.getStatus())) {
            query.and(q -> q.eq(CardSectorPasswordLogDO::getStatus, "UNKNOWN")
                    .or(p -> p.eq(CardSectorPasswordLogDO::getStatus, "PENDING").lt(CardSectorPasswordLogDO::getCreateTime, cutoff)));
        } else if ("PENDING".equals(req.getStatus())) {
            query.eq(CardSectorPasswordLogDO::getStatus, "PENDING").ge(CardSectorPasswordLogDO::getCreateTime, cutoff);
        } else if (req.getStatus() != null && !req.getStatus().isEmpty()) {
            query.eq(CardSectorPasswordLogDO::getStatus, req.getStatus());
        }
        LocalDateTime[] range = req.getCreateTime();
        if (range != null && range.length > 0 && range[0] != null) query.ge(CardSectorPasswordLogDO::getCreateTime, range[0]);
        if (range != null && range.length > 1 && range[1] != null) query.le(CardSectorPasswordLogDO::getCreateTime, range[1]);
        PageResult<CardSectorPasswordLogDO> result = cardSectorPasswordLogMapper.selectPage(req, query);
        result.getList().forEach(entry -> {
            if ("PENDING".equals(entry.getStatus()) && entry.getCreateTime() != null
                    && entry.getCreateTime().isBefore(LocalDateTime.now().minusMinutes(10))) {
                entry.setStatus("UNKNOWN");
                entry.setMessage("超过10分钟未收到回执，实体卡状态未知，请现场核实；配置未因此变更");
            }
        });
        return result;
    }

    CardSectorPasswordLogDO newEntry(Long storeId, Long readerId, String source) {
        CardSectorPasswordLogDO entry = new CardSectorPasswordLogDO();
        entry.setStoreId(storeId);
        entry.setWriteCardId(readerId);
        entry.setSource(source);
        entry.setEvidenceMode(STRICT_EVIDENCE);
        entry.setOperatorId(requireOperatorId());
        entry.setOperatorName(operatorName(entry.getOperatorId()));
        return entry;
    }

    private Long requireOperatorId() {
        Long userId = SecurityFrameworkUtils.getLoginUserId();
        if (userId == null) throw failure(1, "登录状态失效，请重新登录");
        return userId;
    }

    private String operatorName(Long userId) {
        AdminUserRespDTO user = adminUserApi == null ? null : adminUserApi.getUser(userId);
        String name = user == null ? null : user.getNickname();
        if (name == null || name.trim().isEmpty()) name = user == null ? null : user.getUsername();
        return name == null ? String.valueOf(userId) : name;
    }

    WriteCardDO resolveReader(WriteCardPasswordPrepareReqVO req) {
        WriteCardDO reader = req.getId() == null ? null : writeCardMapper.selectByIdAndStoreId(req.getId(), req.getStoreId());
        String deviceMac = req.getDeviceMac() == null ? "" : req.getDeviceMac().trim().toUpperCase(Locale.ROOT);
        if (!deviceMac.isEmpty() && !deviceMac.matches("[0-9A-F]{12}")) throw failure(3, "发卡器MAC必须为12位HEX");
        if (reader == null && req.getId() == null && !deviceMac.isEmpty()) {
            List<WriteCardDO> matches = writeCardMapper.selectListByStoreIdAndDeviceMac(req.getStoreId(), deviceMac);
            if (matches != null && matches.size() == 1) reader = matches.get(0);
        }
        if (reader == null || (!deviceMac.isEmpty() && !deviceMac.equalsIgnoreCase(reader.getDeviceMac()))) {
            throw failure(3, "发卡器不存在、不属于该门店或与当前连接设备不一致，请同步设备后重试");
        }
        return reader;
    }

    static String requireCardUid(String value) {
        String uid = requireHex(value, 12);
        if ("000000000000".equals(uid) || "FFFFFFFFFFFF".equals(uid)) {
            throw failure(7, "未读取到有效实体卡UID，请重新放卡读卡");
        }
        return uid;
    }

    static String normalizeEvidenceMode(String value) {
        String mode = value == null || value.trim().isEmpty() ? STRICT_EVIDENCE : value.trim().toUpperCase(Locale.ROOT);
        if (!STRICT_EVIDENCE.equals(mode) && !LEGACY_EVIDENCE.equals(mode)) {
            throw failure(13, "未知的改密证据模式");
        }
        return mode;
    }

    boolean isLegacyReaderEnabled(String mac) {
        if (mac == null || legacyReadbackMacs == null) return false;
        for (String allowed : legacyReadbackMacs.split("[,;\\s]+")) {
            if (mac.trim().equalsIgnoreCase(allowed.trim())) return true;
        }
        return false;
    }

    private static String deriveReadCommandId(String commandId, long mask) {
        return String.format(Locale.ROOT, "%08X", (Long.parseUnsignedLong(commandId, 16) ^ mask) & 0xFFFFFFFFL);
    }

    private static String normalizeFrame(String value) {
        return value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
    }

    /** Explicit allowlisted profile; no checksum inference and no fallback from strict mode. */
    private boolean hasValidLegacyIssuer(CardSectorPasswordLogDO entry, String frame) {
        return isLegacyReaderEnabled(entry.getDeviceMac()) && frame.matches("[0-9A-F]{128}")
                && frame.startsWith("B3A00101")
                && frame.substring(16, 28).equalsIgnoreCase(entry.getDeviceMac())
                && (frame.startsWith("6008", 28) || frame.startsWith("600A", 28));
    }

    /** Failure replies may use an all-zero/all-FF placeholder when no card UID is available. */
    private static boolean namesDifferentCard(String uid, String expected) {
        return !uid.equals(expected) && !"000000000000".equals(uid) && !"FFFFFFFFFFFF".equals(uid);
    }

    private static boolean hasValidLegacyRead(CardSectorPasswordLogDO entry, String frame, long mask) {
        return frame.matches("[0-9A-F]{128}") && frame.startsWith("B3A20201")
                && frame.substring(8, 16).equals(deriveReadCommandId(entry.getCommandId(), mask))
                && frame.substring(16, 28).equals(entry.getCardNumber())
                && frame.substring(28, 30).equals(String.format(Locale.ROOT, "%02X", entry.getSector()));
    }

    private static boolean hasValidLegacyReads(CardSectorPasswordLogDO entry, String before, String after) {
        return hasValidLegacyRead(entry, before, 0x40000000L)
                && hasValidLegacyRead(entry, after, 0x80000000L)
                && before.substring(30, 126).equals(after.substring(30, 126));
    }

    static boolean hasValidUsbChecksum(String responseHex) {
        int sum = 0;
        for (int i = 0; i < responseHex.length() - 2; i += 2) {
            sum = (sum + Integer.parseInt(responseHex.substring(i, i + 2), 16)) & 0xFF;
        }
        return sum == Integer.parseInt(responseHex.substring(responseHex.length() - 2), 16);
    }

    private static String requireHex(String value, int length) {
        String hex = value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
        if (!hex.matches("[0-9A-F]{" + length + "}")) throw failure(7, "卡片UID格式错误");
        return hex;
    }

    static String digest(String value) {
        try {
            byte[] bytes = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(64);
            for (byte b : bytes) hex.append(String.format(Locale.ROOT, "%02X", b & 0xFF));
            return hex.toString();
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    static ServiceException failure(int suffix, String message) {
        return new ServiceException(new ErrorCode(1_002_098_600 + suffix, message));
    }
}
