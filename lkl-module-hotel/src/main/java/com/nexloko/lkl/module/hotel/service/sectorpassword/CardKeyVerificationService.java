package com.nexloko.lkl.module.hotel.service.sectorpassword;

import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.nexloko.lkl.module.hotel.controller.admin.writecard.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.sectorpassword.CardSectorPasswordLogDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.sectorpassword.SingleCardPasswordConfigDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.writecard.WriteCardDO;
import com.nexloko.lkl.module.hotel.dal.mysql.sectorpassword.CardSectorPasswordLogMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

import static com.nexloko.lkl.module.hotel.service.sectorpassword.CardSectorPasswordService.*;

/** A fresh A202 authenticates the existing target without rewriting the card or changing an earlier write result. */
@Service
public class CardKeyVerificationService {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String PROBE = "CARD_VERIFY_PROBE";
    private static final String VERIFIED = "CARD_VERIFY";
    private static final String LEGACY = "LEGACY_READBACK_V1";
    @Resource private CardSectorPasswordService passwords;
    @Resource private CardSectorPasswordLogMapper logs;

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public WriteCardPasswordPrepareRespVO prepare(WriteCardPasswordPrepareReqVO req) {
        requireLatestMode(req);
        StoreDO store = passwords.lockCardStore(req.getStoreId());
        String uid = requireCardUid(req.getCardNumber());
        int sector = requirePhysicalCardSector(store, req.getSector());
        WriteCardDO reader = passwords.resolveReader(req);
        String mode = normalizeEvidenceMode(req.getEvidenceMode());
        if (LEGACY.equals(mode) && !passwords.isLegacyReaderEnabled(reader.getDeviceMac())) {
            throw failure(11, "该发卡器未启用兼容核验模式");
        }
        SingleCardPasswordConfigDO config = passwords.latestConfig(store.getId(), uid);
        boolean latestOnly = LATEST_MODE.equals(req.getTargetMode());
        if (config == null || !config.getNewPassword().equalsIgnoreCase(req.getExpectedNewPassword())
                || (latestOnly && (req.getConfigId() == null || !req.getConfigId().equals(config.getId())))) {
            throw failure(4, "当前卡片的目标配置已变化，请重新读卡");
        }
        CardSectorPasswordLogDO latest = passwords.latestPhysicalOperation(store.getId(), uid, sector);
        WriteCardPasswordPrepareRespVO result = new WriteCardPasswordPrepareRespVO();
        result.setSector(sector);
        result.setNewPassword(config.getNewPassword());
        result.setEvidenceMode(mode);
        if (latest != null) {
            if ("PENDING".equals(latest.getStatus()) && (latest.getCreateTime() == null ||
                    latest.getCreateTime().isAfter(LocalDateTime.now().minusMinutes(10)))) {
                throw failure(4, "当前扇区有改密操作在进行，请先完成结果回传");
            }
            if (!latestOnly && ("SUCCESS".equals(latest.getStatus()) || "SUCCESS_STALE_CONFIG".equals(latest.getStatus())) &&
                    config.getNewPassword().equals(latest.getNewPassword())) {
                return result;
            }
        }
        CardSectorPasswordLogDO entry = passwords.newEntry(store.getId(), reader.getId(), PROBE);
        entry.setCardNumber(uid);
        entry.setDeviceMac(reader.getDeviceMac());
        entry.setSector(sector);
        entry.setOperationId(UUID.randomUUID().toString());
        entry.setCommandId(String.format(Locale.ROOT, "%08X", RANDOM.nextInt()));
        entry.setEvidenceMode(mode);
        entry.setNewPassword(config.getNewPassword());
        entry.setStatus("PENDING");
        entry.setTargetDigest(snapshot(config, latest));
        entry.setMessage("等待单卡目标密码的只读认证");
        logs.insert(entry);
        result.setOperationId(entry.getOperationId());
        result.setCommandId(entry.getCommandId());
        return result;
    }

    // A late A203 result, another challenge confirmation, or a target change invalidates the pending read.
    private static String snapshot(SingleCardPasswordConfigDO config, CardSectorPasswordLogDO latest) {
        return digest(config.getId() + ":" + config.getNewPassword() + ":" +
                (latest == null ? "" : latest.getId() + ":" + latest.getStatus()));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public boolean confirm(WriteCardPasswordResultReqVO req) {
        StoreDO store = passwords.lockCardStore(req.getStoreId());
        CardSectorPasswordLogDO entry = logs.selectOperationForUpdate(store.getId(), req.getOperationId());
        if (entry == null || (!PROBE.equals(entry.getSource()) && !VERIFIED.equals(entry.getSource())) ||
                !Objects.equals(entry.getOperatorId(), SecurityFrameworkUtils.getLoginUserId())) {
            throw failure(5, "核验会话不存在或不属于当前账号");
        }
        requirePhysicalCardSector(store, entry.getSector());
        String read = frame(req.getResponseHex()), issuer = frame(req.getIssuerResponseHex());
        validateFrames(entry, req, read, issuer);
        String evidence = digest(read + ":" + issuer);
        if (VERIFIED.equals(entry.getSource())) {
            if ("SUCCESS".equals(entry.getStatus()) && evidence.equals(entry.getResponseDigest())) return true;
            throw failure(6, "该核验会话已完成，请重新读卡");
        }
        if (entry.getCreateTime() == null || entry.getCreateTime().isBefore(LocalDateTime.now().minusMinutes(2))) {
            throw failure(4, "核验会话已过期，请重新读卡核验");
        }
        SingleCardPasswordConfigDO config = passwords.latestConfig(store.getId(), entry.getCardNumber());
        CardSectorPasswordLogDO latest = passwords.latestPhysicalOperation(store.getId(), entry.getCardNumber(), entry.getSector());
        if (config == null || !entry.getTargetDigest().equals(snapshot(config, latest))) {
            throw failure(4, "核验期间配置或操作记录已变化，请重新读卡");
        }
        entry.setSource(VERIFIED);
        entry.setStatus("SUCCESS");
        entry.setResponseDigest(evidence);
        entry.setMessage("已使用该卡目标密码完成实卡只读认证");
        if (logs.updateById(entry) != 1) throw failure(8, "核验记录保存失败");
        return true;
    }

    private static String frame(String raw) {
        if (raw == null || !raw.matches("(?i)[0-9a-f]{128}")) throw failure(12, "缺少完整的核验回执");
        return raw.toUpperCase(Locale.ROOT);
    }

    private void validateFrames(CardSectorPasswordLogDO entry, WriteCardPasswordResultReqVO req, String read, String issuer) {
        String issuerId = String.format(Locale.ROOT, "%08X", Long.parseLong(entry.getCommandId(), 16) ^ 0x20000000L);
        String expectedRead = "B3A20201" + entry.getCommandId() + entry.getCardNumber()
                + String.format(Locale.ROOT, "%02X", entry.getSector());
        String expectedIssuer = "B3A00101" + issuerId + entry.getDeviceMac().toUpperCase(Locale.ROOT);
        if (!read.startsWith(expectedRead) || !issuer.startsWith(expectedIssuer) ||
                !entry.getEvidenceMode().equals(normalizeEvidenceMode(req.getEvidenceMode())) ||
                !Boolean.TRUE.equals(req.getNewPasswordReadVerified()) ||
                !entry.getCardNumber().equalsIgnoreCase(req.getVerifiedCardUid()) ||
                !Objects.equals(entry.getSector(), req.getVerifiedSector())) {
            throw failure(12, "核验回执与本次命令、设备、卡片或扇区不符");
        }
        if (LEGACY.equals(entry.getEvidenceMode())) {
            if (!passwords.isLegacyReaderEnabled(entry.getDeviceMac()) || !Boolean.FALSE.equals(req.getDriverCrcVerified())
                    || !(issuer.startsWith("6008", 28) || issuer.startsWith("600A", 28))) {
                throw failure(12, "兼容核验模式的设备或固件不匹配");
            }
        } else if (!Boolean.TRUE.equals(req.getDriverCrcVerified()) || !hasValidUsbChecksum(read)) {
            throw failure(12, "扇区读取回执的 CRC 校验失败");
        }
    }
}
