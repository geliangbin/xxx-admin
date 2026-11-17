package com.nexloko.lkl.module.hotel.service.writecard;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.nexloko.lkl.framework.common.exception.ErrorCode;
import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.nexloko.lkl.module.hotel.constant.CardRecordStatusConstants;
import com.nexloko.lkl.module.hotel.controller.admin.writecard.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.build.BuildDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.cardrecord.CardRecordDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.floor.FloorDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.liveorder.LiveOrderDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.writecard.WriteCardDO;
import com.nexloko.lkl.module.hotel.dal.mysql.build.BuildMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.cardrecord.CardRecordMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.floor.FloorMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.liveorder.LiveOrderMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.writecard.WriteCardMapper;
import com.nexloko.lkl.module.hotel.enums.CardRecordStatusEnum;
import com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants;
import com.nexloko.lkl.module.hotel.enums.OpenApiConstants;
import com.nexloko.lkl.module.hotel.service.writecard.dto.CardRawParseDTO;
import com.nexloko.lkl.module.hotel.service.writecard.dto.RoomAnalysisContextDTO;
import com.nexloko.lkl.module.hotel.util.CardWriteConfigUtil;
import com.nexloko.lkl.module.hotel.util.LockUtil2;
import com.nexloko.lkl.module.hotel.util.LockUtil5;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.*;

/**
 * 酒店写卡器 Service 实现
 */
@Slf4j
@Service
@Validated
public class WriteCardServiceImpl implements WriteCardService {

    private static final DateTimeFormatter LIVE_OUT_TIME_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");


    /**
     * 写卡器发卡类型
     */
    private static final String CARD_SOURCE_WRITE_CARD = "写卡器发卡";

    /**
     * 生效中
     */
    private static final Integer CARD_STATUS_VALID = 1;

    /**
     * 已重制
     */
    private static final Integer CARD_STATUS_REMAKE = 2;

    /**
     * 固定头
     */
    private static final String COMMAND_HEADER = "A4";

    /**
     * 历史默认写卡扇区。真实写卡参数已统一通过 CardWriteConfigUtil 从 h_store 读取。
     */
    private static final Integer DEFAULT_CARD_SECTOR = 5;

    /**
     * 历史默认扇区密码。真实写卡参数已统一通过 CardWriteConfigUtil 从 h_store 读取。
     */
    private static final String DEFAULT_SECTOR_PWD = "FFFFFFFFFFFFFFFF";

    /**
     * 第三段固定写卡命令
     */
    private static final String DEFAULT_END_COMMAND = "30000000000000000000000000000003";


    /**
     * 删除卡时写入卡片的数据块内容
     *
     * 原逻辑是写入 3 段 16 字节全 0 数据：
     *
     * 00000000000000000000000000000000
     */
    private static final String DELETE_CARD_EMPTY_BLOCK = "00000000000000000000000000000000";

    /**
     * 历史删卡默认写卡扇区。真实删卡扇区已改为读取 h_store.cardSector。
     */
    private static final Integer DELETE_CARD_DEFAULT_SECTOR = 5;

    /**
     * 历史默认扇区密码。真实删卡密码已改为读取 h_store.cardSectorPwd。
     */
    private static final String DEFAULT_SECTOR_PASSWORD = "FFFFFFFFFFFFFFFF";

    /**
     * 返回给本地写卡器的操作类型
     *
     * 原代码：
     *
     * jsonObject.put("type", "writecard")
     */
    private static final String WRITE_CARD_TYPE = "writecard";


    /**
     * 卡状态：生效中
     */
    public static final Integer CARD_STATUS_EFFECTIVE = 1;

    /**
     * 卡状态：已重制
     */
    private static final Integer CARD_STATUS_REWRITE = 2;

    /**
     * 卡状态：制卡失败
     */
    private static final Integer CARD_STATUS_FAILED = CardRecordStatusConstants.FAILED;

    /**
     * 卡状态：待本地写卡确认
     */
    private static final Integer CARD_STATUS_PENDING_WRITE = CardRecordStatusConstants.PENDING_WRITE;

    /**
     * 普通客户卡权限
     */
    private static final String CARD_FUNCTION_NORMAL = "04";

    /**
     * 应急卡权限
     */
    private static final String CARD_FUNCTION_EMERGENCY = "03";

    /**
     * 写卡固定扇区
     */
    private static final Integer WRITE_CARD_SECTOR = 5;



    @Resource
    private CardRecordMapper hCardRecordMapper;

    @Resource
    private WriteCardMapper writeCardMapper;

    @Resource
    private CardRecordMapper cardRecordMapper;

    @Resource
    private RoomMapper roomMapper;

    @Resource
    private RoomDeviceBindMapper roomDeviceBindMapper;

    @Resource
    private com.nexloko.lkl.module.hotel.service.writecard.pc.PcRoomCardIsolationService pcRoomCardIsolationService;

    @Resource
    private BuildMapper buildMapper;

    @Resource
    private FloorMapper floorMapper;

    @Resource
    private LiveOrderMapper liveOrderMapper;

    @Resource
    private  StoreMapper storeMapper;



    /**
     * 删除卡时固定写入的 0 数据。
     *
     * 原逻辑中每一段都是：
     * 00000000000000000000000000000000
     */
    private static final String EMPTY_CARD_DATA = "00000000000000000000000000000000";



    /**
     * 历史删卡扇区。保留常量只做兼容，真实写卡参数统一从 h_store 读取。
     */
    private static final Integer DELETE_CARD_SECTOR = 5;




    /**
     * 删卡
     *
     * 这里保持旧业务语义，但补充 storeId 门店隔离：
     *
     * 1. 根据 storeId + cardNumber 查询当前门店最新一条 h_card_record；
     * 2. 如果查到，使用 id + storeId 更新这条记录 status = 3；
     * 3. 如果查不到，不报错，仍然返回清卡指令；
     * 4. 组装写卡器 writecard 指令；
     * 5. 不插入新的 h_card_record 记录。
     *
     * 重要说明：
     * 不能只根据 cardNumber 查询，否则同一个卡号如果在其它门店存在，
     * 会误把其它门店的卡记录标记为失效。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public DeleteProductionCardRespVO deleteProductionCard(DeleteProductionCardReqVO reqVO) {
        validateDeleteProductionCardReqVO(reqVO);

        Long storeId = reqVO.getStoreId();
        Long orderId = reqVO.getOrderId();
        Long roomId = reqVO.getRoomId();
        String cardNumber = StrUtil.trim(reqVO.getCardNumber());

        log.info("[deleteProductionCard][开始删卡，storeId={}, orderId={}, roomId={}, cardNumber={}]",
                storeId, orderId, roomId, cardNumber);

        /*
         * 1. 根据 门店ID + 卡号 查询当前门店最新一条制卡记录
         *
         * 注意：
         * 这里不能再使用 selectLatestByCardNumber(cardNumber)，
         * 否则会跨门店查询到其它门店的卡记录。
         */
        CardRecordDO latestCardRecord = hCardRecordMapper.selectLatestByStoreIdAndCardNumber(
                storeId,
                cardNumber
        );

        /*
         * 2. 如果存在旧记录，则标记为已失效
         *
         * 注意：
         * 更新时也必须带 storeId。
         * 不能只根据 id 更新，避免极端情况下误更新非当前门店数据。
         */
        if (latestCardRecord != null) {
            int updateRows = hCardRecordMapper.updateStatusByIdAndStoreId(
                    latestCardRecord.getId(),
                    storeId,
                    CardRecordStatusEnum.INVALID.getStatus()
            );

            if (updateRows <= 0) {
                log.warn("[deleteProductionCard][卡记录失效更新失败，storeId={}, cardNumber={}, recordId={}]",
                        storeId, cardNumber, latestCardRecord.getId());

                throw exception(CARD_RECORD_UPDATE_FAILED);
            }

            log.info("[deleteProductionCard][卡记录已标记失效，storeId={}, cardNumber={}, recordId={}, updateRows={}]",
                    storeId, cardNumber, latestCardRecord.getId(), updateRows);
        } else {
            /*
             * 保持旧逻辑：
             * 旧逻辑查不到记录也不会报错，仍然返回清卡指令。
             *
             * 只是现在查询范围变成当前门店。
             */
            log.info("[deleteProductionCard][当前门店未查询到卡记录，仍返回清卡指令，storeId={}, cardNumber={}]",
                    storeId, cardNumber);
        }

        /*
         * 3. 组装写卡器删卡指令
         *
         * 注意：
         * 这里仍然只生成清卡指令。
         * 真正操作发卡器的动作由前端或本地写卡器服务完成。
         */
        StoreDO store = getStoreForWriteCardConfig(storeId);
        DeleteProductionCardRespVO respVO = buildDeleteProductionCardCommand(store);

        log.info("[deleteProductionCard][删卡指令生成完成，storeId={}, cardNumber={}, respType={}, sector={}]",
                storeId, cardNumber, respVO.getType(), CardWriteConfigUtil.resolveCardSector(store));

        return respVO;
    }

    /**
     * 参数校验
     *
     * 说明：
     * 1. Controller 上有 @Valid；
     * 2. Service 这里再做一次防御式校验，避免内部调用绕过 Controller；
     * 3. 删卡必须携带 storeId，防止根据 cardNumber 跨门店误更新卡记录。
     */
    private void validateDeleteProductionCardReqVO(DeleteProductionCardReqVO reqVO) {
        if (reqVO == null) {
            throw ServiceExceptionUtil.exception(CARD_NUMBER_REQUIRED);
        }

        if (reqVO.getStoreId() == null) {
            throw ServiceExceptionUtil.exception(STORE_ID_REQUIRED);
        }

        if (StrUtil.isBlank(reqVO.getCardNumber())) {
            throw ServiceExceptionUtil.exception(CARD_NUMBER_REQUIRED);
        }

        reqVO.setCardNumber(StrUtil.trim(reqVO.getCardNumber()));
    }

    /**
     * 构建删卡写卡器指令
     *
     * 返回结构保持和旧 JSONObject 一致：
     *
     * {
     *   "type": "writecard",
     *   "data": [
     *     {
     *       "sector": h_store.cardSector,
     *       "data": [
     *         "00000000000000000000000000000000",
     *         "00000000000000000000000000000000",
     *         "00000000000000000000000000000000"
     *       ],
     *       "sector_pwd": h_store.cardSectorPwd
     *     }
     *   ]
     * }
     */
    private DeleteProductionCardRespVO buildDeleteProductionCardCommand(StoreDO store) {
        List<String> cmdList = new ArrayList<>();
        cmdList.add(EMPTY_CARD_DATA);
        cmdList.add(EMPTY_CARD_DATA);
        cmdList.add(EMPTY_CARD_DATA);

        WriteCardSectorDataVO sectorDataVO = new WriteCardSectorDataVO();
        sectorDataVO.setSector(CardWriteConfigUtil.resolveCardSector(store));
        sectorDataVO.setData(cmdList);
        sectorDataVO.setSectorPwd(CardWriteConfigUtil.resolveCardSectorPwd(store));

        DeleteProductionCardRespVO respVO = new DeleteProductionCardRespVO();
        respVO.setType(WRITE_CARD_TYPE);
        respVO.setData(Collections.singletonList(sectorDataVO));

        return respVO;
    }






    @Override
    public Long createWriteCard(WriteCardCreateReqVO createReqVO) {
        WriteCardDO writeCard = BeanUtils.toBean(createReqVO, WriteCardDO.class);
        writeCard.setUpdateTime(LocalDateTime.now());
        writeCardMapper.insert(writeCard);
        return writeCard.getId();
    }


    @Override
    public void deleteWriteCard(Long id) {
        validateWriteCardExists(id);
        writeCardMapper.deleteById(id);
    }

    @Override
    public WriteCardDO getWriteCard(Long id) {
        return writeCardMapper.selectById(id);
    }

    @Override
    public PageResult<WriteCardDO> getWriteCardPage(WriteCardPageReqVO pageReqVO) {
        return writeCardMapper.selectPage(pageReqVO);
    }

    @Override
    public void refreshWriteCardTime(String deviceMac) {
        if (StrUtil.isBlank(deviceMac)) {
            throw exception(WRITE_CARD_DEVICE_MAC_REQUIRED);
        }
        writeCardMapper.refreshUpdateTimeByDeviceMac(deviceMac, LocalDateTime.now());
    }



    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteWriteCard(Long id, Long storeId) {
        if (id == null) {
            throw exception(WRITE_CARD_ID_REQUIRED);
        }

        if (storeId == null) {
            throw exception(WRITE_CARD_STORE_ID_REQUIRED);
        }

        log.info("[删除写卡器][开始处理，id={}, storeId={}]", id, storeId);

        /*
         * 1. 先校验这条写卡器是否属于当前门店
         *
         * 重点：
         * 不能只根据 id 查询。
         * 必须根据 id + storeId 查询。
         */
        WriteCardDO writeCard = writeCardMapper.selectByIdAndStoreId(id, storeId);
        if (writeCard == null) {
            log.warn("[删除写卡器][写卡器不存在或不属于当前门店，id={}, storeId={}]", id, storeId);
            throw exception(WRITE_CARD_NOT_EXISTS);
        }

        /*
         * 2. 再根据 id + storeId 删除
         *
         * 重点：
         * 这里必须带 storeId。
         * 防止跨门店删除。
         */
        int rows = writeCardMapper.deleteByIdAndStoreId(id, storeId);

        if (rows <= 0) {
            log.warn("[删除写卡器][删除失败，id={}, storeId={}]", id, storeId);
            throw exception(WRITE_CARD_NOT_EXISTS);
        }

        log.info("[删除写卡器][删除成功，id={}, storeId={}, deviceMac={}, rows={}]",
                id, storeId, writeCard.getDeviceMac(), rows);
    }





    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateWriteCard(WriteCardUpdateReqVO updateReqVO) {
        if (updateReqVO == null) {
            throw exception(WRITE_CARD_REQ_REQUIRED);
        }

        Long id = updateReqVO.getId();
        if (id == null) {
            throw exception(WRITE_CARD_ID_REQUIRED);
        }

        Long storeId = updateReqVO.getStoreId();
        if (storeId == null) {
            throw exception(WRITE_CARD_STORE_ID_REQUIRED);
        }

        log.info("[修改写卡器][开始处理，id={}, storeId={}, deviceMac={}, hardwareVersion={}, softwareVersion={}]",
                id,
                storeId,
                updateReqVO.getDeviceMac(),
                updateReqVO.getHardwareVersion(),
                updateReqVO.getSoftwareVersion());

        /*
         * 1. 先根据 id + storeId 查询
         *
         * 重点：
         * 不能只根据 id 查询。
         * 否则 35 门店可能修改到 36 门店的数据。
         */
        WriteCardDO oldWriteCard = writeCardMapper.selectByIdAndStoreId(id, storeId);
        if (oldWriteCard == null) {
            log.warn("[修改写卡器][写卡器不存在或不属于当前门店，id={}, storeId={}]", id, storeId);
            throw exception(WRITE_CARD_NOT_EXISTS);
        }

        /*
         * 2. 如果允许修改 deviceMac，需要做全局唯一校验
         *
         * 注意：
         * deviceMac 是全局唯一，不是门店内唯一。
         *
         * 场景：
         * - 原来是 AABB，修改后还是 AABB：允许
         * - 原来是 AABB，修改成 CCDD，且 CCDD 不存在：允许
         * - 原来是 AABB，修改成 CCDD，但 CCDD 属于其它记录：禁止
         * - CCDD 查出多条：脏数据，禁止
         */
        String newDeviceMac = updateReqVO.getDeviceMac();

        if (StrUtil.isNotBlank(newDeviceMac)) {
            newDeviceMac = newDeviceMac.trim().toUpperCase();
            updateReqVO.setDeviceMac(newDeviceMac);

            List<WriteCardDO> sameDeviceMacList = writeCardMapper.selectListByDeviceMac(newDeviceMac);

            if (CollUtil.isNotEmpty(sameDeviceMacList)) {
                if (sameDeviceMacList.size() > 1) {
                    log.error("[修改写卡器][检测到脏数据，同一个 deviceMac 存在多条记录，deviceMac={}, count={}, records={}]",
                            newDeviceMac, sameDeviceMacList.size(), sameDeviceMacList);
                    throw exception(WRITE_CARD_DEVICE_MAC_DUPLICATE_DIRTY);
                }

                WriteCardDO sameDeviceMacWriteCard = sameDeviceMacList.get(0);

                /*
                 * 如果查出来的 deviceMac 不是当前这条记录，说明被其它写卡器占用了
                 */
                if (!id.equals(sameDeviceMacWriteCard.getId())) {
                    log.warn("[修改写卡器][deviceMac 已被其它写卡器占用，currentId={}, currentStoreId={}, deviceMac={}, existId={}, existStoreId={}]",
                            id,
                            storeId,
                            newDeviceMac,
                            sameDeviceMacWriteCard.getId(),
                            sameDeviceMacWriteCard.getStoreId());

                    throw exception(WRITE_CARD_DEVICE_MAC_ALREADY_EXISTS);
                }
            }
        }

        /*
         * 3. 组装修改对象
         *
         * 注意：
         * storeId 这次只是作为 WHERE 条件使用，
         * 不能被 UPDATE SET store_id = ? 修改掉。
         *
         * id 也不需要放到 SET 里。
         */
        WriteCardDO updateObj = BeanUtils.toBean(updateReqVO, WriteCardDO.class);
        updateObj.setUpdateTime(LocalDateTime.now());

        /*
         * 这两个字段不能参与 SET。
         *
         * WHERE 条件在 mapper.updateByIdAndStoreId(updateObj, id, storeId) 里传。
         */
        updateObj.setId(null);
        updateObj.setStoreId(null);

        int rows = writeCardMapper.updateByIdAndStoreId(updateObj, id, storeId);

        if (rows <= 0) {
            log.warn("[修改写卡器][修改失败，id={}, storeId={}]", id, storeId);
            throw exception(WRITE_CARD_NOT_EXISTS);
        }

        log.info("[修改写卡器][修改成功，id={}, storeId={}, rows={}]", id, storeId, rows);
    }


    @Override
    public WriteCardDO getWriteCard(Long id, Long storeId) {
        return validateWriteCardExists(id, storeId);
    }


    /**
     * 校验写卡器是否存在，并且是否属于当前门店
     *
     * @param id 写卡器 ID
     * @param storeId 门店 ID
     * @return 写卡器信息
     */
    private WriteCardDO validateWriteCardExists(Long id, Long storeId) {
        if (id == null) {
            throw exception(WRITE_CARD_NOT_EXISTS);
        }

        if (storeId == null) {
            throw exception(WRITE_CARD_NOT_EXISTS);
        }

        WriteCardDO writeCard = writeCardMapper.selectByIdAndStoreId(id, storeId);
        if (writeCard == null) {
            throw exception(WRITE_CARD_NOT_EXISTS);
        }

        return writeCard;
    }

    /**
     * 自动同步本地发卡器设备信息。
     *
     * <p>注意：这个方法和 addWriteCard 的定位不同。</p>
     *
     * <ul>
     *     <li>addWriteCard：后台【新增】按钮使用，MAC 已存在必须提示并拒绝创建；</li>
     *     <li>syncWriteCardDevice：房态页 / 入住详情页自动初始化发卡器时使用，MAC 已存在时应该幂等刷新，不应该弹重复新增提示。</li>
     * </ul>
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean syncWriteCardDevice(WriteCardAddReqVO reqVO) {
        if (reqVO == null) {
            throw exception(WRITE_CARD_REQ_REQUIRED);
        }

        Long storeId = reqVO.getStoreId();
        if (storeId == null) {
            throw exception(WRITE_CARD_STORE_ID_REQUIRED);
        }

        String deviceMac = reqVO.getDeviceMac();
        if (StrUtil.isBlank(deviceMac)) {
            throw exception(WRITE_CARD_DEVICE_MAC_REQUIRED);
        }

        deviceMac = deviceMac.trim().toUpperCase();
        String hardwareVersion = StrUtil.trimToEmpty(reqVO.getHardwareVersion());
        String softwareVersion = StrUtil.trimToEmpty(reqVO.getSoftwareVersion());
        LocalDateTime now = LocalDateTime.now();

        List<WriteCardDO> existsList = writeCardMapper.selectListByDeviceMac(deviceMac);
        if (CollUtil.isEmpty(existsList)) {
            WriteCardDO writeCard = new WriteCardDO();
            writeCard.setStoreId(storeId);
            writeCard.setDeviceMac(deviceMac);
            writeCard.setHardwareVersion(hardwareVersion);
            writeCard.setSoftwareVersion(softwareVersion);
            writeCard.setUpdateTime(now);

            writeCardMapper.insert(writeCard);

            log.info("[自动同步发卡器][不存在则新增][storeId={}, deviceMac={}, writeCardId={}]",
                    storeId, deviceMac, writeCard.getId());
            return true;
        }

        if (existsList.size() > 1) {
            log.error("[自动同步发卡器][发现重复脏数据][deviceMac={}, count={}, records={}]",
                    deviceMac, existsList.size(), existsList);
            throw exception(WRITE_CARD_DEVICE_MAC_DUPLICATE_DIRTY);
        }

        WriteCardDO exist = existsList.get(0);

        WriteCardDO updateObj = new WriteCardDO();
        updateObj.setHardwareVersion(hardwareVersion);
        updateObj.setSoftwareVersion(softwareVersion);
        updateObj.setUpdateTime(now);

        int updateRows = writeCardMapper.update(updateObj, new LambdaUpdateWrapper<WriteCardDO>()
                .eq(WriteCardDO::getId, exist.getId())
                .eq(WriteCardDO::getDeleted, false));

        log.info("[自动同步发卡器][已存在则刷新][requestStoreId={}, existStoreId={}, writeCardId={}, deviceMac={}, updateRows={}]",
                storeId, exist.getStoreId(), exist.getId(), deviceMac, updateRows);

        return true;
    }


    /**
     * 添加写卡器。
     *
     * 业务规则：
     * 1. 必须携带 storeId；
     * 2. 必须携带 deviceMac；
     * 3. 新增时 deviceMac 全局唯一，任何门店已有相同 MAC 都不允许再次创建；
     * 4. 如果历史数据已经存在多条相同 MAC，直接提示清理脏数据；
     * 5. 新增接口只做新增，不再把“新增”静默变成“更新版本号”。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Integer addWriteCard(WriteCardAddReqVO reqVO) {
        if (reqVO == null) {
            throw exception(WRITE_CARD_REQ_REQUIRED);
        }

        Long storeId = reqVO.getStoreId();
        if (storeId == null) {
            throw exception(WRITE_CARD_STORE_ID_REQUIRED);
        }

        String deviceMac = reqVO.getDeviceMac();
        if (StrUtil.isBlank(deviceMac)) {
            throw exception(WRITE_CARD_DEVICE_MAC_REQUIRED);
        }

        deviceMac = deviceMac.trim().toUpperCase();
        reqVO.setDeviceMac(deviceMac);

        log.info("[添加写卡器][开始处理][storeId={}, deviceMac={}, hardwareVersion={}, softwareVersion={}]",
                storeId, deviceMac, reqVO.getHardwareVersion(), reqVO.getSoftwareVersion());

        List<WriteCardDO> existsList = writeCardMapper.selectListByDeviceMac(deviceMac);
        if (CollUtil.isNotEmpty(existsList)) {
            if (existsList.size() > 1) {
                log.error("[添加写卡器][发现全局重复写卡器脏数据][deviceMac={}, count={}, records={}]",
                        deviceMac, existsList.size(), existsList);
                throw exception(WRITE_CARD_DEVICE_MAC_DUPLICATE_DIRTY);
            }

            WriteCardDO exist = existsList.get(0);
            log.warn("[添加写卡器][MAC已存在，拒绝新增][requestStoreId={}, existStoreId={}, writeCardId={}, deviceMac={}]",
                    storeId, exist.getStoreId(), exist.getId(), deviceMac);
            throw exception(WRITE_CARD_DEVICE_MAC_ALREADY_EXISTS);
        }

        WriteCardDO writeCard = BeanUtil.toBean(reqVO, WriteCardDO.class);
        writeCard.setStoreId(storeId);
        writeCard.setDeviceMac(deviceMac);
        writeCard.setUpdateTime(LocalDateTime.now());

        int insertRows = writeCardMapper.insert(writeCard);

        log.info("[添加写卡器][新增成功][storeId={}, deviceMac={}, writeCardId={}, insertRows={}]",
                storeId, deviceMac, writeCard.getId(), insertRows);

        return insertRows;
    }

    // =========================================================
    // 制卡核心逻辑
    // =========================================================

    /**
     * 制卡 - 普通房卡
     *
     * 核心修改点：
     * 1. 所有业务查询必须带 storeId；
     * 2. 订单必须属于当前门店；
     * 3. 房间必须属于当前门店；
     * 4. 订单房间必须和当前制卡房间一致；
     * 5. 制卡记录保存必须带 storeId；
     * 6. 旧卡记录重制也只能更新当前门店的数据。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public JSONObject productionCard(ProductionCardReqVO reqVO) {
        return productionCardInternal(reqVO, false);
    }

    /** PC-only route. No request parameter can disable its isolation checks. */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public JSONObject productionCardForPc(ProductionCardReqVO reqVO) {
        if (reqVO == null) {
            throw exception(PRODUCTION_CARD_REQ_EMPTY);
        }
        if (!"制作房卡".equals(StrUtil.trim(reqVO.getCardType()))
                || !("普通卡".equals(StrUtil.trim(reqVO.getPermission()))
                    || "应急卡".equals(StrUtil.trim(reqVO.getPermission())))) {
            throw com.nexloko.lkl.module.hotel.service.writecard.pc.PcRoomCardPolicy.invalid("PC单房卡类型或权限错误");
        }
        String strategy = StrUtil.trim(reqVO.getBaseId());
        if (!"是".equals(strategy) && !"否".equals(strategy)) {
            throw com.nexloko.lkl.module.hotel.service.writecard .pc.PcRoomCardPolicy.invalid("PC制卡baseId策略仅允许是/否");
        }
        return productionCardInternal(reqVO, true);
    }

    private JSONObject productionCardInternal(ProductionCardReqVO reqVO, boolean pcOnly) {
        validateProductionCardReqVO(reqVO);

        Long storeId = reqVO.getStoreId();
        Long roomId = reqVO.getRoomId();
        Long orderId = reqVO.getOrderId();
        String cardNumber = StrUtil.trim(reqVO.getCardNumber());

        /*
         * 1. 查询订单
         *
         * 必须使用 orderId + storeId。
         */
        LiveOrderDO order = liveOrderMapper.selectByIdAndStoreId(orderId, storeId);
        if (order == null) {
            throw exception(PRODUCTION_CARD_ORDER_NOT_EXISTS);
        }

        /*
         * 2. 查询房间，并加 FOR UPDATE 锁
         *
         * 目的：
         * 防止并发制卡时，同一个房间生成重复 messageId。
         */
        RoomDO room = roomMapper.selectByIdAndStoreIdCardForUpdate(roomId, storeId);
        if (room == null) {
            throw exception(PRODUCTION_CARD_ROOM_NOT_EXISTS);
        }

        /*
         * 3. 查询门店
         *
         * 注意：
         * 这里建议方法名叫 selectStoreById，内部按 id + tenant_id + deleted 查询。
         */
        StoreDO store = storeMapper.selectByIdAndStoreId(storeId);
        if (store == null) {
            throw exception(PRODUCTION_CARD_STORE_NOT_EXISTS);
        }

        /*
         * 4. 校验订单是否属于当前房间
         */
        if (order.getRoomId() == null || !Objects.equals(order.getRoomId(), roomId)) {
            log.info("[制卡失败][订单房间不匹配][storeId={}, orderId={}, orderRoomId={}, reqRoomId={}]",
                    storeId, orderId, order.getRoomId(), roomId);
            throw exception(PRODUCTION_CARD_ORDER_ROOM_NOT_MATCH);
        }

        /*
         * 5. 校验房间主门锁设备。
         * h_room.device_id 已删除，制卡必须从 h_room_device_bind 获取当前主门锁。
         */
        RoomDeviceBindDO masterLock = roomDeviceBindMapper.selectMasterLockByRoomId(storeId, roomId);
        if (masterLock == null || StrUtil.isBlank(masterLock.getDeviceMac())) {
            throw exception(PRODUCTION_CARD_ROOM_DEVICE_EMPTY);
        }
        // 兼容后续 buildProductionCardCommand 里继续使用 room.getDeviceId() 构建门锁 MAC。
        room.setDeviceId(pcOnly
                ? com.nexloko.lkl.module.hotel.service.writecard.pc.PcRoomCardPolicy.mac(masterLock.getDeviceMac())
                : masterLock.getDeviceMac());

        /*
         * 6. 校验门店编码
         */
        if (StrUtil.isBlank(store.getCode())) {
            throw exception(PRODUCTION_CARD_STORE_CODE_EMPTY);
        }

        /*
         * 7. 校验订单离店时间
         */
        if (order.getLiveOutAt() == null) {
            throw exception(PRODUCTION_CARD_LIVE_OUT_TIME_EMPTY);
        }

        /*
         * 8. 建议校验离店时间不能小于当前时间
         */
        if (!order.getLiveOutAt().isAfter(LocalDateTime.now())) {
            log.warn("[制卡失败][订单离店时间已过期][storeId={}, orderId={}, liveOutAt={}]",
                    storeId, orderId, order.getLiveOutAt());
            throw exception(PRODUCTION_CARD_LIVE_OUT_TIME_EXPIRED);
        }

        /*
         * 9. 解析卡功能模式
         *
         * 应急卡 = 03
         * 普通卡 = 04
         */
        String functionMode = resolveFunctionMode(reqVO.getPermission(), reqVO.getCardType());

        /*
         * 10. 解析 / 生成 baseId
         */
        String baseId = resolveCustomerBaseId(reqVO, store);

        /*
         * 11. 构建 A4 写卡指令
         */
        log.info("[制房卡][准备生成A4指令][storeId={}, storeCode={}, roomId={}, roomDeviceId={}, orderId={}, liveOutAt={}, cardType={}, functionMode={}, baseId={}]",
                storeId,
                store.getCode(),
                roomId,
                room.getDeviceId(),
                orderId,
                order.getLiveOutAt(),
                reqVO.getCardType(),
                functionMode,
                baseId);

        String cmdStr = buildProductionCardCommand(roomId, room, store, order, baseId, functionMode);
        if (pcOnly) {
            // The legacy allocator persists the number but does not advance the in-memory room.
            // Seed the PC retry allocator with the just-issued number so collision retries progress.
            room.setDeviceNumber(cmdStr.substring(2, 8));
            try {
                cmdStr = pcRoomCardIsolationService.protect(store, roomId, room.getDeviceId(), cmdStr, () -> {
                    String next = nextMessageCode(store.getId(), roomId, room);
                    room.setDeviceNumber(next);
                    return next;
                });
            } catch (ServiceException ex) {
                throw ex;
            } catch (Exception ex) {
                log.error("[PC制卡隔离校验失败][storeId={}, roomId={}]", storeId, roomId, ex);
                throw exception(PRODUCTION_CARD_CMD_BUILD_ERROR);
            }
        }

        log.info("[制房卡][A4指令生成完成][storeId={}, storeCode={}, roomId={}, orderId={}, cmd={}]",
                storeId,
                store.getCode(),
                roomId,
                orderId,
                cmdStr);

        /*
         * 12. 构建写卡器 JSON
         *
         * 必须保持和旧逻辑完全一致：
         * 1. cmdStr[0, 32)
         * 2. cmdStr[32, end) + 固定补位
         * 3. 300000...
         */
        JSONObject writeCardJson = buildWriteCardJson(cmdStr, store);
        if (pcOnly) {
            JSONObject context = new JSONObject();
            context.put("storeId", String.valueOf(storeId));
            context.put("roomId", String.valueOf(roomId));
            context.put("orderId", String.valueOf(orderId));
            context.put("cardNumber", cardNumber);
            context.put("targetMac", room.getDeviceId());
            context.put("functionMode", functionMode);
            context.put("command", cmdStr);
            writeCardJson.put("roomCardContext", context);
        }

        /*
         * 13. 保存制卡记录
         */
        saveCardRecordRoom(reqVO, order, baseId, cmdStr, writeCardJson);

        log.info("[制卡成功][storeId={}, roomId={}, orderId={}, cardNumber={}, cardType={}, baseId={}, cmd={}]",
                storeId, roomId, orderId, cardNumber, reqVO.getCardType(), baseId, cmdStr);

        return writeCardJson;
    }

    /**
     * 保存普通房卡制卡记录
     *
     * 新逻辑：
     * 1. 必须校验 storeId；
     * 2. 根据 storeId + cardNumber 查询当前门店下最新制卡记录；
     * 3. 如果存在，将旧记录状态改成 2 = 已重制；
     * 4. 更新旧记录时必须带 storeId，不能只按 id 更新；
     * 5. 插入新的制卡记录时必须写入 storeId；
     * 6. 防止不同门店相同 cardNumber 时误更新其它门店数据。
     */
    private void saveCardRecordRoom(ProductionCardReqVO reqVO,
                                    LiveOrderDO order,
                                    String baseId,
                                    String cmdStr,
                                    JSONObject writeCardJson) {

        if (reqVO == null) {
            throw exception(CARD_RECORD_SAVE_FAILED);
        }

        if (order == null) {
            throw exception(PRODUCTION_CARD_ORDER_NOT_EXISTS);
        }

        Long storeId = reqVO.getStoreId();
        Long orderId = reqVO.getOrderId();
        Long roomId = reqVO.getRoomId();
        String cardNumber = StrUtil.trim(reqVO.getCardNumber());

        if (storeId == null) {
            throw exception(STORE_ID_REQUIRED);
        }

        if (orderId == null) {
            throw exception(PRODUCTION_CARD_ORDER_NOT_EXISTS);
        }

        if (roomId == null) {
            throw exception(PRODUCTION_CARD_ROOM_NOT_EXISTS);
        }

        if (StrUtil.isBlank(cardNumber)) {
            throw exception(PRODUCTION_CARD_CARD_NUMBER_EMPTY);
        }

        if (order.getLiveOutAt() == null) {
            throw exception(PRODUCTION_CARD_LIVE_OUT_TIME_EMPTY);
        }

        if (StrUtil.isBlank(baseId)) {
            throw exception(PRODUCTION_CARD_CMD_BUILD_ERROR);
        }

        if (StrUtil.isBlank(cmdStr)) {
            throw exception(PRODUCTION_CARD_CMD_BUILD_ERROR);
        }
        /*
         * 1. 先插入“待写卡确认”记录。
         *
         * 注意：这里不能在生成后台指令时就把旧卡批量改成“已重制”，否则本地发卡器真实
         * 写卡失败时，会出现：新卡失败 + 旧卡也被解除绑定。
         *
         * 正确流程：
         * 1）/production 只生成指令并落一条待确认记录；
         * 2）前端调用本地发卡器；
         * 3）本地成功后回调 /production/write-result，再把新记录改为“生效中”，并把旧生效
         *    记录改为“已重制”；
         * 4）本地失败后回调 /production/write-result，只把新记录改为“制卡失败”，旧卡继续有效。
         */
        LocalDateTime now = LocalDateTime.now();

        CardRecordDO newRecord = new CardRecordDO();
        newRecord.setId(null);

        newRecord.setStoreId(storeId);
        newRecord.setOrderId(orderId);
        newRecord.setRoomId(roomId);
        newRecord.setCardNumber(cardNumber);

        newRecord.setType(normalizeRecordSource(reqVO.getType()));
        // 写卡器发卡不写备注，备注只保留给 C 端客人自助续卡。
        newRecord.setRemark(null);

        /*
         * 普通房卡有效期以订单离店时间为准。
         */
        newRecord.setValidTime(order.getLiveOutAt());

        newRecord.setBaseId(baseId);
        newRecord.setCmd(cmdStr);
        newRecord.setCardContent(writeCardJson == null ? null : writeCardJson.toString());

        newRecord.setFloorArr(reqVO.getFloorArr());
        newRecord.setBuildArr(reqVO.getBuildArr());
        /*
         * 后端此时只是生成写卡指令，还不知道本地发卡器是否真正写入成功。
         * 所以不能直接保存为“生效中”，避免错误显示。
         */
        newRecord.setStatus(CARD_STATUS_PENDING_WRITE);

        newRecord.setCreateTime(now);
        newRecord.setUpdateTime(now);

        String operatorName = getOperatorName();
        newRecord.setCreator(operatorName);
        newRecord.setUpdater(operatorName);
        newRecord.setCardType(normalizeRecordCardType(reqVO.getCardType()));
        newRecord.setPermission(normalizeRecordPermission(reqVO.getPermission(), reqVO.getCardType()));
        newRecord.setCardContent(appendWriteResultToCardContent(
                newRecord.getCardContent(),
                false,
                "等待本地发卡器写卡确认",
                null,
                null
        ));

        int insertCount = cardRecordMapper.insert(newRecord);
        if (insertCount != 1) {
            log.warn("[新增制卡记录失败][storeId={}, orderId={}, roomId={}, cardNumber={}, insertCount={}]",
                    storeId, orderId, roomId, cardNumber, insertCount);
            throw exception(CARD_RECORD_SAVE_FAILED);
        }

        log.info("[新增待确认制卡记录成功][storeId={}, newRecordId={}, orderId={}, roomId={}, cardNumber={}, status={}]",
                storeId,
                newRecord.getId(),
                newRecord.getOrderId(),
                newRecord.getRoomId(),
                newRecord.getCardNumber(),
                newRecord.getStatus());
    }

    /**
     * 校验写卡器是否存在
     */
    private void validateWriteCardRoomExists(Long id) {
        WriteCardDO writeCard = writeCardMapper.selectById(id);
        if (writeCard == null) {
            throw exception(WRITE_CARD_NOT_EXISTS);
        }
    }

    /**
     * 校验发卡器 MAC
     */
    private void validateDeviceMac(String deviceMac) {
        if (StrUtil.isBlank(deviceMac)) {
            throw exception(WRITE_CARD_DEVICE_MAC_REQUIRED);
        }
    }

    /**
     * 校验制卡参数
     */
    private void validateProductionCardReqVO(ProductionCardReqVO reqVO) {
        if (reqVO == null) {
            throw exception(PRODUCTION_CARD_REQ_EMPTY);
        }

        if (reqVO.getStoreId() == null) {
            throw exception(STORE_ID_REQUIRED);
        }

        if (reqVO.getRoomId() == null) {
            throw exception(PRODUCTION_CARD_ROOM_ID_REQUIRED);
        }

        if (reqVO.getOrderId() == null) {
            throw exception(PRODUCTION_CARD_ORDER_ID_REQUIRED);
        }

        if (StrUtil.isBlank(reqVO.getCardNumber())) {
            throw exception(PRODUCTION_CARD_CARD_NUMBER_EMPTY);
        }

        if (StrUtil.isBlank(reqVO.getCardType())) {
            throw exception(PRODUCTION_CARD_CARD_TYPE_REQUIRED);
        }

        if (StrUtil.isBlank(reqVO.getBaseId())) {
            throw exception(PRODUCTION_CARD_BASE_ID_REQUIRED);
        }

        reqVO.setCardNumber(StrUtil.trim(reqVO.getCardNumber()));
        reqVO.setCardType(StrUtil.trim(reqVO.getCardType()));
        reqVO.setBaseId(StrUtil.trim(reqVO.getBaseId()));

        /*
         * 房卡权限独立于 cardType：
         * - cardType 只表示“制作房卡”；
         * - permission 才表示“普通卡 / 应急卡”。
         *
         * 为兼容旧前端：permission 为空时按普通卡处理；
         * 但一旦传入，只允许普通卡 / 应急卡，避免传错后仍生成普通卡。
         */
        reqVO.setPermission(normalizeRoomCardPermission(reqVO.getPermission(), reqVO.getCardType()));
    }

    /**
     * 解析卡权限类型
     *
     * 旧逻辑：
     *
     * String cType = "04";
     * if (hCardRecord.getCardType().contains("应急卡")) {
     *     cType = "03";
     * }
     */
    private String resolveFunctionMode(String permission, String cardType) {
        String normalizedPermission = normalizeRoomCardPermission(permission, cardType);
        if ("应急卡".equals(normalizedPermission)) {
            return CARD_FUNCTION_EMERGENCY;
        }
        if ("普通卡".equals(normalizedPermission)) {
            return CARD_FUNCTION_NORMAL;
        }
        throw exception(CARD_RECORD_PERMISSION_INVALID);
    }

    /**
     * 解析房卡权限。
     *
     * <p>核心规则：房卡 A4 功能码不能再从 cardType 判断，必须从 permission 判断。</p>
     *
     * <ul>
     *     <li>permission = 普通卡 / 普通权限 / NORMAL / 1 -> 普通卡 -> 0x04</li>
     *     <li>permission = 应急卡 / 应急权限 / EMERGENCY / 2 -> 应急卡 -> 0x03</li>
     *     <li>permission 为空时，为兼容旧前端，才从 cardType 兜底判断；仍判断不到则默认普通卡。</li>
     * </ul>
     */
    private String normalizeRoomCardPermission(String permission, String cardType) {
        String value = StrUtil.trimToNull(permission);
        if (value != null) {
            if ("普通卡".equals(value) || "普通权限".equals(value)
                    || "NORMAL".equalsIgnoreCase(value) || "1".equals(value)) {
                return "普通卡";
            }
            if ("应急卡".equals(value) || "应急权限".equals(value)
                    || "EMERGENCY".equalsIgnoreCase(value) || "2".equals(value)) {
                return "应急卡";
            }
            if (value.contains("普通")) {
                return "普通卡";
            }
            if (value.contains("应急")) {
                return "应急卡";
            }
            throw exception(CARD_RECORD_PERMISSION_INVALID);
        }

        String rawCardType = StrUtil.trimToNull(cardType);
        if (rawCardType != null) {
            if (rawCardType.contains("应急")) {
                return "应急卡";
            }
            if (rawCardType.contains("普通")) {
                return "普通卡";
            }
        }

        return "普通卡";
    }

    /**
     * 解析客户卡 baseId
     *
     * 完整保留旧逻辑：
     *
     * if (hCardRecord.getBaseId().contains("否")) {
     *     if (store.getBaseIdCustomer() == null) {
     *         bId = getUTCDateTime(now);
     *         storeMapper.updateBaseIdCustomer(store.getId(), bId);
     *     } else {
     *         bId = store.getBaseIdCustomer();
     *     }
     * } else {
     *     bId = getUTCDateTime(now);
     *     storeMapper.updateStoreBaseIdCustomer(bId, store.getId());
     * }
     */
    /**
     * 解析客户卡 baseId
     *
     * 旧逻辑保持不变：
     * 1. baseId 包含“否”：
     *    - 如果门店已有 baseIdCustomer，则复用；
     *    - 如果没有，则生成新的当前时间 baseId；
     * 2. baseId 不包含“否”：
     *    - 强制生成新的当前时间 baseId。
     */
    private String resolveCustomerBaseId(ProductionCardReqVO reqVO, StoreDO store) {
        if (reqVO == null) {
            log.info("[制房卡失败][解析客户卡baseId失败][原因=请求参数为空]");
            throw exception(PRODUCTION_CARD_REQ_EMPTY);
        }

        if (store == null || store.getId() == null) {
            log.warn("[制房卡失败][解析客户卡baseId失败][原因=门店为空]");
            throw exception(PRODUCTION_CARD_STORE_NOT_EXISTS);
        }

        String requestBaseId = StrUtil.trimToEmpty(reqVO.getBaseId());
        String storeBaseIdCustomer = normalizeBaseIdForUse(store.getBaseIdCustomer());

        boolean reuseOldBaseId = StrUtil.contains(requestBaseId, "否");

        String baseId;

        if (reuseOldBaseId) {
            if (StrUtil.isNotBlank(storeBaseIdCustomer)) {
                baseId = storeBaseIdCustomer;

                log.info("[制房卡][复用客户卡baseId][storeId={}, requestBaseId={}, baseId={}]",
                        store.getId(), requestBaseId, baseId);

                return baseId;
            }

            baseId = generateCurrentBaseId();

            int updateCount = storeMapper.updateBaseIdCustomer(store.getId(), baseId);
            if (updateCount <= 0) {
                log.warn("[制房卡失败][初始化客户卡baseId失败][storeId={}, baseId={}]",
                        store.getId(), baseId);
                throw exception(PRODUCTION_CARD_CMD_BUILD_ERROR);
            }

            log.info("[制房卡][初始化客户卡baseId][storeId={}, oldBaseId={}, newBaseId={}]",
                    store.getId(), storeBaseIdCustomer, baseId);

            return baseId;
        }

        baseId = generateCurrentBaseId();

        int updateCount = storeMapper.updateBaseIdCustomer(store.getId(), baseId);
        if (updateCount <= 0) {
            log.warn("[制房卡失败][更新客户卡baseId失败][storeId={}, oldBaseId={}, newBaseId={}]",
                    store.getId(), storeBaseIdCustomer, baseId);
            throw exception(PRODUCTION_CARD_CMD_BUILD_ERROR);
        }

        log.info("[制房卡][重新生成客户卡baseId][storeId={}, requestBaseId={}, oldBaseId={}, newBaseId={}]",
                store.getId(), requestBaseId, storeBaseIdCustomer, baseId);

        return baseId;
    }

    /**
     * 生成当前客户卡 baseId
     *
     * 当前系统规则：
     * 当前北京时间 -> Unix秒 -> 8位HEX
     */
    private String generateCurrentBaseId() {
        return CardWriteConfigUtil.generateBaseId();
    }
    /**
     * 生成制卡指令
     *
     * 旧 body 结构：
     *
     * messageId + timeUTC + build_num + floor_num + baseId + function_mode
     */
    private String buildProductionCardCommand(Long roomId,
                                              RoomDO room,
                                              StoreDO store,
                                              LiveOrderDO order,
                                              String baseId,
                                              String functionMode) {
        try {
            String header = "A4";

            String buildNum = "00";
            String floorNum = "0000";

            String hotelUuid = StrUtil.trim(store.getCode());
            String macValue = StrUtil.trim(room.getDeviceId());

            if (StrUtil.isBlank(hotelUuid)) {
                throw exception(PRODUCTION_CARD_STORE_CODE_EMPTY);
            }

            if (StrUtil.isBlank(macValue)) {
                throw exception(PRODUCTION_CARD_ROOM_DEVICE_EMPTY);
            }

            if (StrUtil.isBlank(baseId) || baseId.length() != 8) {
                log.warn("[生成制卡指令失败][baseId非法][storeId={}, roomId={}, baseId={}]",
                        store.getId(), roomId, baseId);
                throw exception(PRODUCTION_CARD_CMD_BUILD_ERROR);
            }

            if (StrUtil.isBlank(functionMode) || functionMode.length() != 2) {
                log.warn("[生成制卡指令失败][functionMode非法][storeId={}, roomId={}, functionMode={}]",
                        store.getId(), roomId, functionMode);
                throw exception(PRODUCTION_CARD_CMD_BUILD_ERROR);
            }

            LocalDateTime liveOutAt = order.getLiveOutAt();
            if (liveOutAt == null) {
                throw exception(PRODUCTION_CARD_LIVE_OUT_TIME_EMPTY);
            }

            /*
             * 固定中国时区，避免服务器系统时区不同导致 timeUTC 不一致。
             */
            Date liveOutDate = Date.from(liveOutAt.atZone(ZoneId.of("Asia/Shanghai")).toInstant());

            String dateTime = formatDateTime(liveOutDate);
            String timeUTC = getUTCDateTime(dateTime);

            if (StrUtil.isBlank(timeUTC) || timeUTC.length() != 8) {
                log.warn("[生成制卡指令失败][timeUTC非法][storeId={}, roomId={}, liveOutAt={}, timeUTC={}]",
                        store.getId(), roomId, liveOutAt, timeUTC);
                throw exception(PRODUCTION_CARD_CMD_BUILD_ERROR);
            }

            String messageId = nextMessageCode(store.getId(), roomId, room);

            if (StrUtil.isBlank(messageId) || messageId.length() != 6) {
                log.warn("[生成制卡指令失败][messageId非法][storeId={}, roomId={}, messageId={}]",
                        store.getId(), roomId, messageId);
                throw exception(PRODUCTION_CARD_CMD_BUILD_ERROR);
            }

            String body = messageId + timeUTC + buildNum + floorNum + baseId + functionMode;

            /*
             * body 应该固定 30 位：
             * messageId 6
             * timeUTC 8
             * buildNum 2
             * floorNum 4
             * baseId 8
             * functionMode 2
             */
            if (body.length() != 30) {
                log.warn("[生成制卡指令失败][body长度错误][storeId={}, roomId={}, body={}, length={}]",
                        store.getId(), roomId, body, body.length());
                throw exception(PRODUCTION_CARD_CMD_BUILD_ERROR);
            }

            String pwd = LockUtil2.secret(header + body + macValue + hotelUuid);

            if (StrUtil.isBlank(pwd) || pwd.length() != 6) {
                log.warn("[生成制卡指令失败][pwd非法][storeId={}, roomId={}, pwd={}]", store.getId(), roomId, pwd);
                throw exception(PRODUCTION_CARD_CMD_BUILD_ERROR);
            }

            byte crc = LockUtil2.calcCrc1(header, body + pwd);
            String crcStr = String.format("%02X", crc);

            String cmdStr = header + body + pwd + crcStr;

            if (cmdStr.length() != 40) {
                log.warn("[生成制卡指令失败][cmd长度错误][storeId={}, roomId={}, cmd={}, length={}]",
                        store.getId(), roomId, cmdStr, cmdStr.length());
                throw exception(PRODUCTION_CARD_CMD_BUILD_ERROR);
            }

            log.info("[生成制卡指令成功][roomId={}, macValue={}, hotelUuid={}, messageId={}, timeUTC={}, baseId={}, functionMode={}, cmd={}]",
                    roomId, macValue, hotelUuid, messageId, timeUTC, baseId, functionMode, cmdStr);

            return cmdStr;

        } catch (ServiceException ex) {
            throw ex;
        } catch (Exception ex) {
            log.error("[生成制卡指令失败][roomId={}, orderId={}, storeId={}]",
                    roomId,
                    order == null ? null : order.getId(),
                    store == null ? null : store.getId(),
                    ex);
            throw exception(PRODUCTION_CARD_CMD_BUILD_ERROR);
        }
    }

    /**
     * 生成门锁消息号。
     *
     * 等价旧逻辑 roomService.messageCode(roomId)。
     *
     * 旧逻辑：
     * 1. deviceNumber 为空时，从 000001 开始；
     * 2. 到 999999 时重置；
     * 3. 不足 6 位左侧补 0；
     * 4. 更新 h_room.deviceNumber。
     */
    private String nextMessageCode(Long storeId, Long roomId, RoomDO room) {
        if (storeId == null) {
            throw exception(STORE_ID_REQUIRED);
        }
        if (roomId == null) {
            throw exception(PRODUCTION_CARD_ROOM_NOT_EXISTS);
        }
        if (room == null) {
            throw exception(PRODUCTION_CARD_ROOM_NOT_EXISTS);
        }

        String oldNumber = StrUtil.trim(room.getDeviceNumber());
        String newNumber;

        if (StrUtil.isBlank(oldNumber)) {
            newNumber = "000001";
        } else {
            if (!oldNumber.matches("\\d{1,6}")) {
                log.info("[生成门锁消息号失败][deviceNumber格式错误][storeId={}, roomId={}, deviceNumber={}]",
                        storeId, roomId, oldNumber);
                throw exception(PRODUCTION_CARD_DEVICE_NUMBER_INVALID);
            }

            int num = Integer.parseInt(oldNumber);

            if (num >= 999999) {
                num = 1;
            } else {
                num++;
            }

            newNumber = String.format("%06d", num);
        }

        int updateCount = roomMapper.updateRoomDeviceNumber(roomId, storeId, newNumber);
        if (updateCount != 1) {
            log.warn("[更新房间messageId失败][storeId={}, roomId={}, oldNumber={}, newNumber={}, updateCount={}]",
                    storeId, roomId, oldNumber, newNumber, updateCount);
            throw exception(PRODUCTION_CARD_UPDATE_ROOM_DEVICE_NUMBER_FAILED);
        }

        return newNumber;
    }

    /**
     * 构造写卡 JSON
     *
     * 旧逻辑：
     *
     * cmd1 = cmdStr.substring(0, 32)
     * cmd2 = cmdStr.substring(32)
     *
     * data:
     * 1. cmd1
     * 2. cmd2 + 000000000000000000000002
     * 3. 30000000000000000000000000000003
     */
    private JSONObject buildWriteCardRoomJson(String cmdStr) {
        String cmd1 = cmdStr.substring(0, 32);
        String cmd2 = cmdStr.substring(32);

        List<String> cmdList = new ArrayList<>();
        cmdList.add(cmd1);
        cmdList.add(cmd2 + "000000000000000000000002");
        cmdList.add("30000000000000000000000000000003");

        JSONObject sectorJson = new JSONObject();
        sectorJson.put("sector", WRITE_CARD_SECTOR);
        sectorJson.put("data", cmdList);
        sectorJson.put("sector_pwd", DEFAULT_SECTOR_PASSWORD);

        JSONArray dataArray = new JSONArray();
        dataArray.add(sectorJson);

        JSONObject result = new JSONObject();
        result.put("type", "writecard");
        result.put("data", dataArray);

        return result;
    }

    /**
     * 保存制卡记录
     *
     * 保留旧逻辑：
     * 1. 根据 cardNumber 查询最新记录；
     * 2. 如果存在，将旧记录状态改成 2=已重制；
     * 3. 插入新的制卡记录。
     */
    private void saveCardRecord(ProductionCardReqVO reqVO,
                                LiveOrderDO order,
                                String baseId,
                                String cmdStr,
                                JSONObject writeCardJson) {
        String cardNumber = StrUtil.trim(reqVO.getCardNumber());
        Long storeId = reqVO.getStoreId();

        int preRewriteCount = cardRecordMapper.rewriteEffectiveByStoreIdAndCardNumber(
                storeId,
                cardNumber,
                CARD_STATUS_REWRITE,
                null
        );
        if (preRewriteCount > 0) {
            log.info("[旧卡记录批量改为已重制][storeId={}, cardNumber={}, count={}]",
                    storeId, cardNumber, preRewriteCount);
        }

        CardRecordDO newRecord = new CardRecordDO();
        newRecord.setId(null);
        newRecord.setStoreId(reqVO.getStoreId());
        newRecord.setOrderId(reqVO.getOrderId());
        newRecord.setRoomId(reqVO.getRoomId());
        newRecord.setCardNumber(cardNumber);
        newRecord.setType(normalizeRecordSource(reqVO.getType()));
        // 写卡器发卡不写备注，备注只保留给 C 端客人自助续卡。
        newRecord.setRemark(null);
        newRecord.setCreateTime(LocalDateTime.now());

        // 旧逻辑：有效期以订单离店时间为准
        newRecord.setValidTime(order.getLiveOutAt());

        newRecord.setCreateTime(LocalDateTime.now());
        newRecord.setBaseId(baseId);
        newRecord.setCmd(cmdStr);

        // 旧代码没有强制 setStatus，这里为了不改变前端传参语义：
        // 前端传什么，就保存什么；如果前端不传，则默认生效中。
        newRecord.setStatus(reqVO.getStatus() == null ? CARD_STATUS_EFFECTIVE : reqVO.getStatus());

        String operatorName = getOperatorName();
        newRecord.setCreator(operatorName);
        newRecord.setUpdater(operatorName);
        newRecord.setCardType(normalizeRecordCardType(reqVO.getCardType()));
        newRecord.setCardContent(writeCardJson == null ? null : writeCardJson.toString());
        newRecord.setPermission(normalizeRecordPermission(reqVO.getPermission(), reqVO.getCardType()));
        newRecord.setFloorArr(reqVO.getFloorArr());
        newRecord.setBuildArr(reqVO.getBuildArr());

        cardRecordMapper.insert(newRecord);

        cardRecordMapper.rewriteEffectiveByStoreIdAndCardNumber(
                storeId,
                cardNumber,
                CARD_STATUS_REWRITE,
                newRecord.getId()
        );

        log.info("[新增制卡记录成功][newRecordId={}, orderId={}, roomId={}, cardNumber={}, status={}]",
                newRecord.getId(), newRecord.getOrderId(), newRecord.getRoomId(),
                newRecord.getCardNumber(), newRecord.getStatus());
    }

    /**
     * 获取当前操作人
     */
    private String getOperatorName() {
        String username = SecurityFrameworkUtils.getLoginUsername();
        if (StrUtil.isNotBlank(username)) {
            return username;
        }
        // OpenAPI 调用时没有登录用户，返回 OpenApi
        return OpenApiConstants.OPERATOR_OPEN_API;
    }


    /**
     * Date 格式化为 yyyy-MM-dd HH:mm:ss
     */
    private String formatDateTime(Date date) {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(date);
    }

    /**
     * 将 yyyy-MM-dd HH:mm:ss 转为 8 位 UTC 时间戳 HEX。
     *
     * 例如：
     * 2026-02-20 14:00:00 -> 8位大写十六进制
     *
     * 如果你旧项目已有 getUTCDateTime 方法，也可以直接复用旧方法。
     */
    private String getUTCDateRoomTime(String dateTime) {
        LocalDateTime localDateTime = LocalDateTime.parse(
                dateTime,
                DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
        );

        long epochSecond = localDateTime.atZone(ZoneId.systemDefault()).toEpochSecond();

        String hex = Long.toHexString(epochSecond).toUpperCase();

        while (hex.length() < 8) {
            hex = "0" + hex;
        }

        if (hex.length() > 8) {
            hex = hex.substring(hex.length() - 8);
        }

        return hex;
    }



    @Override
    @Transactional(rollbackFor = Exception.class)
    public CardAnalysisRespVO analysisCard(CardAnalysisReqVO reqVO) {
        validateCardAnalysisReq(reqVO);

        Long storeId = reqVO.getStoreId();

        CardRawParseDTO raw = parseRawCardCommand(reqVO);

        log.info("[卡片分析] 开始分析卡片 storeId={}, cardNumber={}, roomMac={}, buildCode={}, floorCode={}, roomCode={}, cardTypeCode={}",
                storeId,
                reqVO.getCardNumber(),
                raw.getRoomMac(),
                raw.getBuildCode(),
                raw.getFloorCode(),
                raw.getRoomCode(),
                raw.getCardTypeCode());

        // 1. 读卡时顺便更新门锁电量
        // 必须加 storeId，避免相同 deviceId / MAC 跨门店误更新
        if (StrUtil.isNotBlank(raw.getRoomMac())) {
            int updatePowerCount = roomMapper.updateRoomPowerByStoreIdAndDeviceId(
                    storeId,
                    String.valueOf(raw.getPowerDecimal()),
                    raw.getRoomMac()
            );

            log.info("[卡片分析] 更新门锁电量完成 storeId={}, roomMac={}, power={}, updateCount={}",
                    storeId,
                    raw.getRoomMac(),
                    raw.getPowerDecimal(),
                    updatePowerCount);
        }

        // 2. 根据卡号 + 门店ID 查询最新制卡记录
        CardRecordDO cardRecord = cardRecordMapper.selectLatestByCardNumberAndStoreId(
                reqVO.getCardNumber(),
                storeId
        );

        if (cardRecord == null) {
            log.warn("[卡片分析] 未查询到当前门店的制卡记录 storeId={}, cardNumber={}",
                    storeId,
                    reqVO.getCardNumber());
            throw exception(CARD_RECORD_NOT_EXISTS);
        }

        // 3. 二次校验，防止历史脏数据或者 Mapper 写错
        if (cardRecord.getStoreId() == null || !Objects.equals(cardRecord.getStoreId(), storeId)) {
            log.warn("[卡片分析] 制卡记录门店不匹配 requestStoreId={}, recordStoreId={}, cardRecordId={}, cardNumber={}",
                    storeId,
                    cardRecord.getStoreId(),
                    cardRecord.getId(),
                    reqVO.getCardNumber());
            throw exception(CARD_RECORD_STORE_NOT_MATCH);
        }

        // 4. 查询房间，必须 roomId + storeId
        RoomDO room = null;
        if (cardRecord.getRoomId() != null) {
            room = roomMapper.selectByIdAndStoreId(cardRecord.getRoomId(), storeId);
        }

        // 5. 组装公共字段
        CardAnalysisRespVO respVO = buildBaseAnalysisResp(reqVO, raw, cardRecord);
        respVO.setStoreId(storeId);

        // 6. 查询门锁实际识别到的房间，必须 storeId + roomMac。
        // 注意：这里的“门锁所在房间号”要显示真实房间号 h_room.num；
        // 上方“卡片所属房间”显示房间别名 h_room.nickNum，两者不能再混用。
        RoomDO lockBoundRoom = fillLockRoomDisplay(respVO, storeId, raw);

        // 7. 解析刷卡信息中的楼栋 / 楼层
        // 关键修正：刷卡信息主展示优先取“门锁 MAC 当前后台绑定房间”的楼栋楼层；
        // cmd 里的楼栋楼层作为“门锁上报值”保留，用于判断门锁内部数据是否和后台绑定不一致。
        fillReadBuildAndFloor(respVO, storeId, raw, cardRecord, room, lockBoundRoom, room == null);

        // 8. 房间不存在：保持旧逻辑，返回房间 /、退房时间 /，然后继续解析卡片权限和状态
        if (room == null) {
            respVO.setRoomName("/");
            respVO.setRoomAlias("/");
            respVO.setRoomNo("/");
            respVO.setEndTime("/");

            fillCardPermission(respVO, cardRecord);
            refreshCardStatusWhenRoomNotExists(respVO, cardRecord, raw);
            fillAnalysisConsistency(respVO);

            log.info("[卡片分析] 卡片分析完成：房间不存在 storeId={}, cardNumber={}, cardRecordId={}, cardTypeCode={}, cardType1={}, status={}",
                    storeId,
                    reqVO.getCardNumber(),
                    cardRecord.getId(),
                    raw.getCardTypeCode(),
                    respVO.getCardType1(),
                    respVO.getStatus());

            return respVO;
        }

        // 9. 房间存在：查询订单，必须 orderId + storeId
        LiveOrderDO liveOrder = null;
        if (cardRecord.getOrderId() != null) {
            liveOrder = liveOrderMapper.selectByIdAndStoreId(cardRecord.getOrderId(), storeId);
        }

        // 10. 查询房间关联的楼栋 / 楼层，必须 roomId + storeId
        RoomAnalysisContextDTO roomContext = roomMapper.selectRoomAnalysisContext(
                cardRecord.getRoomId(),
                storeId
        );

        fillRoomCardInfo(respVO, roomContext);

        // 11. 房间名称和退房时间
        fillRoomNameAndEndTime(respVO, room, cardRecord, liveOrder);

        // 12. 卡片状态判断
        refreshCardStatusWhenRoomExists(respVO, cardRecord, raw);
        fillAnalysisConsistency(respVO);

        log.info("[卡片分析] 卡片分析完成 storeId={}, cardNumber={}, cardRecordId={}, roomId={}, cardTypeCode={}, cardType1={}, status={}",
                storeId,
                reqVO.getCardNumber(),
                cardRecord.getId(),
                room.getId(),
                raw.getCardTypeCode(),
                respVO.getCardType1(),
                respVO.getStatus());

        return respVO;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean confirmProductionCardWriteResult(ProductionCardWriteResultReqVO reqVO) {
        if (reqVO == null) {
            throw exception(CARD_RECORD_SAVE_FAILED);
        }
        if (reqVO.getStoreId() == null) {
            throw exception(STORE_ID_REQUIRED);
        }
        String cardNumber = StrUtil.trim(reqVO.getCardNumber());
        if (StrUtil.isBlank(cardNumber)) {
            throw exception(PRODUCTION_CARD_CARD_NUMBER_EMPTY);
        }

        Long storeId = reqVO.getStoreId();
        CardRecordDO latest = reqVO.getOrderId() != null && reqVO.getRoomId() != null
                ? cardRecordMapper.selectLatestProductionRecord(
                        storeId, reqVO.getOrderId(), reqVO.getRoomId(), cardNumber)
                : cardRecordMapper.selectLatestByStoreIdAndCardNumber(storeId, cardNumber);
        if (latest == null) {
            log.warn("[制卡结果回传][未找到制卡记录][storeId={}, cardNumber={}, success={}]",
                    storeId, cardNumber, reqVO.getSuccess());
            return false;
        }

        LocalDateTime now = LocalDateTime.now();
        String operatorName = getOperatorName();
        boolean success = Boolean.TRUE.equals(reqVO.getSuccess());

        if (success) {
            int rewriteCount = cardRecordMapper.rewriteEffectiveByStoreIdAndCardNumber(
                    storeId,
                    cardNumber,
                    CARD_STATUS_REWRITE,
                    latest.getId()
            );
            if (rewriteCount > 0) {
                log.info("[制卡结果回传][写卡成功，旧卡记录改为已重制][storeId={}, cardNumber={}, latestId={}, rewriteCount={}]",
                        storeId, cardNumber, latest.getId(), rewriteCount);
            }
        }

        CardRecordDO updateObj = new CardRecordDO();
        updateObj.setId(latest.getId());
        updateObj.setStatus(success ? CARD_STATUS_EFFECTIVE : CARD_STATUS_FAILED);
        updateObj.setUpdater(operatorName);
        updateObj.setUpdateTime(now);
        updateObj.setCardContent(appendWriteResultToCardContent(
                latest.getCardContent(),
                success,
                success ? "写卡成功" : StrUtil.blankToDefault(reqVO.getFailReason(), "本地发卡器写卡失败"),
                reqVO.getLocalCode(),
                reqVO.getLocalRaw()
        ));

        int updateCount = cardRecordMapper.updateById(updateObj);
        log.info("[制卡结果回传][完成][storeId={}, cardNumber={}, recordId={}, success={}, status={}, updateCount={}]",
                storeId, cardNumber, latest.getId(), success, updateObj.getStatus(), updateCount);
        return updateCount > 0;
    }

    private String appendWriteResultToCardContent(String cardContent,
                                                  boolean success,
                                                  String message,
                                                  String localCode,
                                                  String localRaw) {
        JSONObject json;
        try {
            json = StrUtil.isBlank(cardContent) ? new JSONObject() : JSONUtil.parseObj(cardContent);
        } catch (Exception ex) {
            json = new JSONObject();
            json.put("originCardContent", cardContent);
        }

        String safeMessage = StrUtil.blankToDefault(message, success ? "写卡成功" : "写卡失败");
        boolean pending = !success && (safeMessage.contains("等待") || safeMessage.contains("待"));
        json.put("writeSuccess", success);
        json.put("writeStatus", pending ? "PENDING" : (success ? "SUCCESS" : "FAIL"));
        json.put("writeMessage", safeMessage);
        if (StrUtil.isNotBlank(localCode)) {
            json.put("localCode", localCode);
        }
        if (StrUtil.isNotBlank(localRaw)) {
            json.put("localRaw", localRaw);
        }
        json.put("writeResultTime", LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        return json.toString();
    }

    private void validateWriteCardExists(Long id) {
        if (id == null || writeCardMapper.selectById(id) == null) {
            throw exception(WRITE_CARD_NOT_EXISTS);
        }
    }

    private void validateCardAnalysisReq(CardAnalysisReqVO reqVO) {
        if (reqVO == null) {
            throw exception(CARD_ANALYSIS_CMD_REQUIRED);
        }
        if (StrUtil.isBlank(reqVO.getCardNumber())) {
            throw exception(CARD_ANALYSIS_CARD_NUMBER_REQUIRED);
        }
        if (reqVO.getStoreId() == null) {
            throw exception(STORE_ID_REQUIRED);
        }
        if (StrUtil.isBlank(reqVO.getCmd())) {
            throw exception(CARD_ANALYSIS_CMD_REQUIRED);
        }
        if (StrUtil.isBlank(reqVO.getCmd1())) {
            throw exception(CARD_ANALYSIS_CMD1_REQUIRED);
        }

        String cmd = normalizeAnalysisHexField(reqVO.getCmd());
        String cmd1 = normalizeAnalysisHexField(reqVO.getCmd1());
        String cardNumber = StrUtil.trim(reqVO.getCardNumber());

        validateAnalysisHexField(
                "cmd",
                cmd,
                50,
                CARD_ANALYSIS_CMD_FORMAT_ERROR,
                "cmd 应由本地发卡器 readcardanalyze 返回的 block0 + block1 + block2 拼接而成，至少 50 位十六进制字符；字段位置：0-8 发生时间，8-10 电量，10-12 执行结果，12-14 门锁状态，14-22 门锁基准ID，22-24 楼栋，24-26 楼层，26-34 房间编码，34-36 扇区，36-48 门锁MAC，48-50 卡类型。"
        );
        validateAnalysisHexField(
                "cmd1",
                cmd1,
                32,
                CARD_ANALYSIS_CMD1_FORMAT_ERROR,
                "cmd1 应由本地发卡器 readcard 返回的卡片扇区 block0 + block1 + block2 拼接而成，至少 32 位十六进制字符；字段位置：8-16 卡片UTC时间，16-18 楼栋权限位，18-22 楼层权限位，22-30 卡片基准ID，30-32 功能模式。"
        );

        reqVO.setCmd(cmd);
        reqVO.setCmd1(cmd1);
        reqVO.setCardNumber(cardNumber);
    }

    private String normalizeAnalysisHexField(String value) {
        return StrUtil.blankToDefault(value, "")
                .replaceAll("\\s+", "")
                .toUpperCase(Locale.ROOT);
    }

    private void validateAnalysisHexField(String fieldName,
                                          String value,
                                          int minLength,
                                          ErrorCode errorCode,
                                          String formatHelp) {
        if (StrUtil.isBlank(value)) {
            throwDetailedAnalysisFormatException(errorCode, fieldName + " 不能为空。" + formatHelp);
        }

        String lower = value.toLowerCase(Locale.ROOT);
        if ("[objectobject]".equals(lower) || "[object Object]".equals(value)) {
            throwDetailedAnalysisFormatException(
                    errorCode,
                    fieldName + " 收到的是 [object Object]，不是卡片十六进制指令。原因是前端把本地发卡器返回的对象直接拼成字符串了；请取本地发卡器返回的 data[0].data 或 data.data 中的 block0、block1、block2，再拼接成 " + fieldName + "。"
            );
        }

        if ("undefined".equals(lower) || "null".equals(lower) || "nan".equals(lower)) {
            throwDetailedAnalysisFormatException(
                    errorCode,
                    fieldName + " 收到的是 " + value + "，不是卡片十六进制指令。请先确认本地发卡器已经读到卡片并返回有效数据。"
            );
        }

        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            boolean hexChar = (ch >= '0' && ch <= '9') || (ch >= 'A' && ch <= 'F');
            if (!hexChar) {
                throwDetailedAnalysisFormatException(
                        errorCode,
                        fieldName + " 包含非十六进制字符，位置 " + (i + 1) + "，字符“" + ch + "”，当前值预览：" + previewAnalysisValue(value) + "。" + formatHelp
                );
            }
        }

        if (value.length() < minLength) {
            throwDetailedAnalysisFormatException(
                    errorCode,
                    fieldName + " 长度不足，当前 " + value.length() + " 位，至少需要 " + minLength + " 位。当前值预览：" + previewAnalysisValue(value) + "。" + formatHelp
            );
        }

        if (value.length() % 2 != 0) {
            throwDetailedAnalysisFormatException(
                    errorCode,
                    fieldName + " 长度必须是偶数位十六进制字符，当前 " + value.length() + " 位。当前值预览：" + previewAnalysisValue(value) + "。"
            );
        }
    }

    private void throwDetailedAnalysisFormatException(ErrorCode errorCode, String message) {
        throw ServiceExceptionUtil.exception0(errorCode.getCode(), message);
    }

    private String previewAnalysisValue(String value) {
        if (value == null) {
            return "";
        }
        return value.length() <= 80 ? value : value.substring(0, 80) + "...";
    }

    /**
     * 解析 cmd/cmd1。
     */
    /**
     * 解析 cmd/cmd1。
     */
    private CardRawParseDTO parseRawCardCommand(CardAnalysisReqVO reqVO) {
        String cmd = reqVO.getCmd();
        String cmd1 = reqVO.getCmd1();

        String cardBaseId = safeSubstring(cmd1, 22, 30);
        String cardUtcTimeStr = safeSubstring(cmd1, 8, 16);
        String cardBuildMask = safeSubstring(cmd1, 16, 18);
        String cardFloorMask = safeSubstring(cmd1, 18, 22);
        String functionMode = safeSubstring(cmd1, 30, 32);
        String utcTimeStr = cmd.substring(0, 8);

        String power = cmd.substring(8, 10);
        int powerDecimal = Integer.parseInt(power, 16);

        String executeResult = cmd.substring(10, 12);
        String lockStatus = cmd.substring(12, 14);
        String baseId = cmd.substring(14, 22);
        String buildCode = cmd.substring(22, 24);
        String floorCode = cmd.substring(24, 26);
        String roomCode = cmd.substring(26, 34);
        String sector = cmd.substring(34, 36);
        String roomMac = cmd.substring(36, 48);

        // 新增：读卡指令中的卡类型编码
        String cardTypeCode = cmd.substring(48, 50).toUpperCase();

        if (roomCode.length() >= 8 && roomCode.substring(6, 8).contains("FF")) {
            roomCode = roomCode.substring(0, 6);
        }

        CardRawParseDTO dto = new CardRawParseDTO();
        dto.setCardBaseId(cardBaseId);
        dto.setCardUtcTimeStr(cardUtcTimeStr);
        dto.setCardBuildMask(cardBuildMask);
        dto.setCardFloorMask(cardFloorMask);
        dto.setFunctionMode(functionMode);
        dto.setUtcTimeStr(utcTimeStr);
        dto.setPowerHex(power);
        dto.setPowerDecimal(powerDecimal);
        dto.setExecuteResult(executeResult);
        dto.setLockStatus(lockStatus);
        dto.setBaseId(baseId);
        dto.setBuildCode(buildCode);
        dto.setFloorCode(floorCode);
        dto.setRoomCode(roomCode);
        dto.setSector(sector);
        dto.setRoomMac(roomMac);
        dto.setCreator(SecurityFrameworkUtils.getLoginUsername());
        dto.setUpdater(SecurityFrameworkUtils.getLoginUsername());
        dto.setCardTypeCode(cardTypeCode);

        return dto;
    }

    private CardAnalysisRespVO buildBaseAnalysisResp(CardAnalysisReqVO reqVO,
                                                     CardRawParseDTO raw,
                                                     CardRecordDO cardRecord) {
        CardAnalysisRespVO respVO = new CardAnalysisRespVO();

        String cardUtcTime = LockUtil5.reverseTimeConverter(raw.getCardUtcTimeStr());
        String utcTime = LockUtil5.reverseTimeConverter(raw.getUtcTimeStr());

        respVO.setCardNumber(reqVO.getCardNumber());
        respVO.setCardUtcTime(cardUtcTime);
        respVO.setUtcTime(raw.getUtcTimeStr().contains("00000000") ? "/" : utcTime);
        respVO.setPower(String.valueOf(raw.getPowerDecimal()));
        respVO.setExecuteResult(LockUtil5.getExecuteResult(raw.getExecuteResult()));
        respVO.setBaseId(raw.getBaseId());
        respVO.setRoomCode(formatRoomCode(raw.getRoomCode()));
        respVO.setLockStatus(LockUtil5.getLockStatus(raw.getLockStatus()));
        respVO.setUpdater(resolveRecordUpdater(cardRecord, raw));
        respVO.setCreateTime(cardRecord.getCreateTime());
        respVO.setCardSector(raw.getSector());
        respVO.setCardMac(raw.getRoomMac());
        respVO.setCardBaseId(raw.getCardBaseId());
        respVO.setReadBuildMask(raw.getBuildCode());
        respVO.setReadFloorMask(raw.getFloorCode());
        respVO.setCardBuildMask(raw.getCardBuildMask());
        respVO.setCardFloorMask(raw.getCardFloorMask());
        respVO.setFunctionMode(raw.getFunctionMode());
        respVO.setCreator(resolveRecordCreator(cardRecord, raw));

        // 数据库制卡记录中的卡类型，例如：楼层卡、楼栋卡、全通卡
        respVO.setCardType(cardRecord.getCardType());

        // 新增：读卡指令中解析出来的卡类型，例如：C1 -> 制作房卡，CD -> 临时制卡
        respVO.setCardType1(parseCardTypeName(raw.getCardTypeCode()));

        return respVO;
    }

    private String resolveRecordCreator(CardRecordDO cardRecord, CardRawParseDTO raw) {
        if (cardRecord != null && StrUtil.isNotBlank(cardRecord.getCreator())) {
            return cardRecord.getCreator();
        }
        if (cardRecord != null && StrUtil.isNotBlank(cardRecord.getUpdater())) {
            return cardRecord.getUpdater();
        }
        return raw == null ? getOperatorName() : StrUtil.blankToDefault(raw.getCreator(), getOperatorName());
    }

    private String resolveRecordUpdater(CardRecordDO cardRecord, CardRawParseDTO raw) {
        if (cardRecord != null && StrUtil.isNotBlank(cardRecord.getUpdater())) {
            return cardRecord.getUpdater();
        }
        if (cardRecord != null && StrUtil.isNotBlank(cardRecord.getCreator())) {
            return cardRecord.getCreator();
        }
        return raw == null ? getOperatorName() : StrUtil.blankToDefault(raw.getUpdater(), getOperatorName());
    }

    private String safeSubstring(String value, int beginIndex, int endIndex) {
        if (value == null || value.length() < endIndex || beginIndex < 0 || beginIndex >= endIndex) {
            return "";
        }
        return value.substring(beginIndex, endIndex);
    }

    /**
     * 填充最后一次刷卡开门时，门锁实际所在房间。
     *
     * 这里必须区分两套来源：
     * 1. cmd 里面的 roomCode：门锁刷卡日志里“锁内存储/上报的房号”，这是本次刷卡现场证据；
     * 2. h_room_device_bind：后台当前设备绑定关系，这是后台配置证据。
     *
     * 原 lock-server 只通过 roomMac 查 h_room.device_id -> nickNum，迁移到当前项目后如果仍只看绑定关系，
     * 会把“门锁内部房号/楼层和后台绑定不一致”的问题隐藏掉。
     */
    private RoomDO fillLockRoomDisplay(CardAnalysisRespVO respVO, Long storeId, CardRawParseDTO raw) {
        if (respVO == null) {
            return null;
        }

        String lockMac = raw == null ? null : raw.getRoomMac();
        String lockStoredRoomNo = normalizeDisplayText(formatRoomCode(raw == null ? null : raw.getRoomCode()));
        boolean hasLockStoredRoomNo = isValidRoomDisplay(lockStoredRoomNo);

        respVO.setLockStoredRoomNo(hasLockStoredRoomNo ? lockStoredRoomNo : "/");

        RoomDO boundRoom = null;
        if (storeId != null && StrUtil.isNotBlank(lockMac)) {
            boundRoom = roomMapper.selectByStoreIdAndDeviceId(storeId, lockMac);
        }

        String boundRoomNo = "/";
        String boundRoomAlias = "/";
        if (boundRoom != null) {
            boundRoomNo = resolveRoomNo(boundRoom);
            boundRoomAlias = resolveRoomAlias(boundRoom);
        }
        respVO.setLockBoundRoomNo(boundRoomNo);
        respVO.setLockBoundRoomAlias(boundRoomAlias);

        /*
         * 展示优先级：
         * - 有刷卡日志房号时，优先显示锁内房号。这才是本次刷卡时门锁自己上报的数据；
         * - 没有刷卡日志房号时，再兜底显示后台绑定房间；
         * - 两者都没有，显示 /，前端会提示“未匹配到门锁房间”。
         */
        String displayRoomNo;
        String displayRoomAlias;
        String source;
        if (hasLockStoredRoomNo) {
            displayRoomNo = lockStoredRoomNo;
            displayRoomAlias = Objects.equals(normalizeCompareText(lockStoredRoomNo), normalizeCompareText(boundRoomNo)) ? boundRoomAlias : "/";
            source = "LOCK_LOG";
        } else if (isValidRoomDisplay(boundRoomNo)) {
            displayRoomNo = boundRoomNo;
            displayRoomAlias = boundRoomAlias;
            source = "DB_BIND";
        } else {
            displayRoomNo = "/";
            displayRoomAlias = "/";
            source = "NONE";
        }

        respVO.setLockRoomNo(displayRoomNo);
        respVO.setLockRoomAlias(displayRoomAlias);
        respVO.setLockRoomName(displayRoomNo);
        respVO.setLockRoomSource(source);

        log.info("[卡片分析][门锁所在房间解析] storeId={}, lockMac={}, lockStoredRoomNo={}, boundRoomNo={}, boundRoomAlias={}, displayRoomNo={}, source={}",
                storeId,
                lockMac,
                respVO.getLockStoredRoomNo(),
                boundRoomNo,
                boundRoomAlias,
                displayRoomNo,
                source);
        return boundRoom;
    }

    private boolean isValidRoomDisplay(String value) {
        String text = normalizeDisplayText(value);
        if (StrUtil.isBlank(text) || "/".equals(text)) {
            return false;
        }
        String normalized = text.replaceAll("[^0-9A-Za-z]", "").toUpperCase();
        return StrUtil.isNotBlank(normalized)
                && !normalized.matches("0+")
                && !normalized.matches("F+");
    }

    private String normalizeDisplayText(String value) {
        if (StrUtil.isBlank(value)) {
            return "/";
        }
        String text = value.trim();
        if (StrUtil.isBlank(text)
                || "null".equalsIgnoreCase(text)
                || "undefined".equalsIgnoreCase(text)) {
            return "/";
        }
        return text;
    }

    private String normalizeCompareText(String value) {
        String text = normalizeDisplayText(value);
        if ("/".equals(text)) {
            return "";
        }
        return text.replace("房", "")
                .replace("栋", "")
                .replace("层", "")
                .replace(" ", "")
                .trim()
                .toUpperCase();
    }

    /**
     * 真实房间号：后台房间管理列表里的“房间号”，对应 h_room.num。
     */
    private String resolveRoomNo(RoomDO room) {
        if (room == null) {
            return "/";
        }
        if (StrUtil.isNotBlank(room.getNum())) {
            return room.getNum();
        }
        // 旧数据可能没有 num，兜底别名，避免界面空白。
        if (StrUtil.isNotBlank(room.getNickNum())) {
            return room.getNickNum();
        }
        if (StrUtil.isNotBlank(room.getName())) {
            return room.getName();
        }
        return "/";
    }

    /**
     * 房间别名：后台房间管理列表里的“房间别名”，对应 h_room.nickNum。
     */
    private String resolveRoomAlias(RoomDO room) {
        if (room == null) {
            return "/";
        }
        if (StrUtil.isNotBlank(room.getNickNum())) {
            return room.getNickNum();
        }
        if (StrUtil.isNotBlank(room.getName())) {
            return room.getName();
        }
        if (StrUtil.isNotBlank(room.getNum())) {
            return room.getNum();
        }
        return "/";
    }

    /**
     * 解析读卡指令中的卡类型编码。
     *
     * C1 制作房卡
     * C2 楼层卡
     * C3 楼栋卡
     * C4 通卡
     * CB 离线制作房卡
     * CC 多卡开门
     * CD 临时制卡
     */
    private String parseCardTypeName(String cardTypeCode) {
        if (StrUtil.isBlank(cardTypeCode)) {
            return "未知卡类型";
        }

        switch (cardTypeCode) {
            case "C1":
                return "制作房卡";
            case "C2":
                return "楼层卡";
            case "C3":
                return "楼栋卡";
            case "C4":
                return "通卡";
            case "CB":
                return "离线制作房卡";
            case "CC":
                return "多卡开门";
            case "CD":
                return "临时制卡";
            default:
                return "未知卡类型：" + cardTypeCode;
        }
    }

    /**
     * 发卡来源统一保存。
     *
     * <p>写卡器入口如果前端漏传 type，也统一落“写卡器发卡”，避免列表来源为空。</p>
     */
    private String normalizeRecordSource(String source) {
        return StrUtil.blankToDefault(StrUtil.trim(source), CARD_SOURCE_WRITE_CARD);
    }

    /**
     * cardType 只保存“卡种”，不能再保存普通卡/应急卡权限。
     */
    private String normalizeRecordCardType(String cardType) {
        String value = StrUtil.trimToNull(cardType);
        if (value == null) {
            return "制作房卡";
        }

        switch (value) {
            case "ROOM_CARD":
            case "房卡":
            case "普通房卡":
            case "普通卡":
            case "应急卡":
            case "制作房卡普通卡":
            case "制作房卡应急卡":
            case "制作房卡":
                return "制作房卡";
            case "FLOOR_CARD":
            case "制作楼层卡":
            case "制作楼层卡普通卡":
            case "制作楼层卡应急卡":
            case "楼层卡普通卡":
            case "楼层卡应急卡":
            case "楼层卡":
                return "楼层卡";
            case "BUILDING_CARD":
            case "制作楼栋卡":
            case "制作楼栋卡普通卡":
            case "制作楼栋卡应急卡":
            case "楼栋卡普通卡":
            case "楼栋卡应急卡":
            case "楼栋卡":
                return "楼栋卡";
            case "MASTER_CARD":
            case "制作通卡":
            case "制作通卡普通卡":
            case "制作通卡应急卡":
            case "全通卡":
            case "通卡普通卡":
            case "通卡应急卡":
            case "通卡":
                return "通卡";
            case "CB":
            case "离线制作房卡":
            case "离线制客房卡":
                return "离线制客房卡";
            case "CC":
            case "多卡开门":
                return "多卡开门";
            case "CD":
            case "临时制卡":
                return "临时制卡";
            default:
                if (value.contains("楼层")) {
                    return "楼层卡";
                }
                if (value.contains("楼栋")) {
                    return "楼栋卡";
                }
                if (value.contains("通卡") || value.contains("全通")) {
                    return "通卡";
                }
                if (value.contains("房卡")) {
                    return "制作房卡";
                }
                return value;
        }
    }

    /**
     * permission 只保存“普通卡/应急卡”。
     *
     * <p>兼容旧前端把普通卡/应急卡误传到 cardType 的情况。</p>
     */
    private String normalizeRecordPermission(String permission, String cardType) {
        String value = StrUtil.trimToNull(permission);
        if ("普通卡".equals(value) || "应急卡".equals(value)) {
            return value;
        }

        String rawCardType = StrUtil.trimToNull(cardType);
        if ("普通卡".equals(rawCardType) || "应急卡".equals(rawCardType)) {
            return rawCardType;
        }
        if (rawCardType != null && rawCardType.contains("应急")) {
            return "应急卡";
        }
        return "普通卡";
    }


    /**
     * 计算卡片信息与刷卡信息的一致性。
     *
     * 这一步不是为了拦截返回，而是为了让前端明确提示：
     * - 卡片绑定房间和实际刷卡门锁房间是否一致；
     * - 卡片楼栋/楼层和门锁日志楼栋/楼层是否一致；
     * - 卡片基准ID和门锁基准ID是否一致。
     */
    private void fillAnalysisConsistency(CardAnalysisRespVO respVO) {
        if (respVO == null) {
            return;
        }

        boolean roomMismatch = isComparableMismatch(respVO.getRoomNo(), respVO.getLockRoomNo());
        boolean buildMismatch = isComparableMismatch(respVO.getCardBuild(), respVO.getBuild());
        boolean floorMismatch = isComparableMismatch(respVO.getCardFloor(), respVO.getFloor());
        boolean baseIdMismatch = isComparableMismatch(respVO.getCardBaseId(), respVO.getBaseId());

        respVO.setRoomMismatch(roomMismatch);
        respVO.setBuildMismatch(buildMismatch);
        respVO.setFloorMismatch(floorMismatch);
        respVO.setBaseIdMismatch(baseIdMismatch);

        List<String> warnings = new ArrayList<>();
        if (roomMismatch) {
            warnings.add("卡片绑定房间与本次刷卡门锁房间不一致");
        }
        if (buildMismatch) {
            warnings.add("卡片楼栋与本次刷卡门锁楼栋不一致");
        }
        if (floorMismatch) {
            warnings.add("卡片楼层与本次刷卡门锁楼层不一致");
        }
        if (baseIdMismatch) {
            warnings.add("卡片基准ID与门锁当前基准ID不一致");
        }
        if (Boolean.TRUE.equals(respVO.getLockBuildBindMismatch())) {
            warnings.add("门锁上报楼栋与后台绑定楼栋不一致，请检查门锁初始化/设备绑定关系");
        }
        if (Boolean.TRUE.equals(respVO.getLockFloorBindMismatch())) {
            warnings.add("门锁上报楼层与后台绑定楼层不一致，请检查门锁初始化/设备绑定关系");
        }
        if (isValidRoomDisplay(respVO.getLockStoredRoomNo())
                && isValidRoomDisplay(respVO.getLockBoundRoomNo())
                && !Objects.equals(normalizeCompareText(respVO.getLockStoredRoomNo()), normalizeCompareText(respVO.getLockBoundRoomNo()))) {
            warnings.add("门锁日志房号与后台设备绑定房间不一致，请检查门锁初始化/设备绑定关系");
        }

        respVO.setAnalysisWarning(warnings.isEmpty() ? null : String.join("；", warnings));
    }

    private boolean isComparableMismatch(String left, String right) {
        String l = normalizeCompareText(left);
        String r = normalizeCompareText(right);
        if (StrUtil.isBlank(l) || StrUtil.isBlank(r)) {
            return false;
        }
        if (l.contains("未识别") || r.contains("未识别")) {
            return false;
        }
        return !Objects.equals(l, r);
    }

    private String formatRoomCode(String roomCode) {
        if (StrUtil.isBlank(roomCode)) {
            return roomCode;
        }
        if (roomCode.contains("FFFFFF") || roomCode.contains("000000")) {
            return roomCode;
        }
        return LockUtil5.hexToAscii(roomCode);
    }

    /**
     * 解析刷卡信息中的楼栋 / 楼层。
     *
     * 重要说明：
     * 1. cmd 里的 buildCode / floorCode 是“最后一次刷卡开门记录”里门锁回传的权限位；
     * 2. cmd1 里的 cardBuildMask / cardFloorMask 是“卡片内容”里写入的权限位；
     * 3. 刷卡失败、校验密码失败、门锁未识别时，cmd 里的楼栋楼层经常为 00 / FF / 无效值，
     *    这时不能直接显示“未识别”，要兜底使用 cmd1 或制卡记录对应房间的楼栋楼层。
     */
    private void fillReadBuildAndFloor(CardAnalysisRespVO respVO,
                                       Long storeId,
                                       CardRawParseDTO raw,
                                       CardRecordDO cardRecord,
                                       RoomDO cardRoom,
                                       RoomDO lockBoundRoom,
                                       boolean roomNotExists) {
        boolean appendUnit = !roomNotExists;

        /*
         * 一、先解析 cmd 中门锁本次上报的楼栋楼层。
         *
         * 注意：这里对齐原 lock-server 的逻辑：
         * - cmd.buildCode 是楼栋编码/楼栋下标，优先按后台楼栋 code 匹配；
         * - cmd.floorCode 是该楼栋下的“楼层下标”，不是楼层 bit 掩码。
         *
         * v6 之前把 cmd.floorCode 优先当 bit 掩码处理，容易把“门锁上报值”和“后台真实绑定值”混在一起。
         */
        String reportedBuildText = null;
        String reportedFloorText = null;
        if (raw != null && isReadablePermissionValue(raw.getBuildCode()) && isReadablePermissionValue(raw.getFloorCode())) {
            reportedBuildText = resolveReadBuildTextByCodeOrIndex(storeId, raw.getBuildCode(), appendUnit);
            reportedFloorText = resolveReadFloorTextByBuildCodeAndFloorIndex(storeId, raw.getBuildCode(), raw.getFloorCode(), appendUnit);
        }
        respVO.setLockReportedBuild(StrUtil.blankToDefault(reportedBuildText, "/"));
        respVO.setLockReportedFloor(StrUtil.blankToDefault(reportedFloorText, "/"));

        /*
         * 二、再取门锁 MAC 在后台当前绑定房间的楼栋楼层。
         *
         * 你截图里的场景就是：门锁 MAC 在房间管理里绑定 805 / 8楼，
         * 但 cmd 日志上报 7楼。主展示应显示后台真实绑定 8楼，同时保留“门锁上报 7楼”的异常提示。
         */
        String boundBuildText = null;
        String boundFloorText = null;
        if (lockBoundRoom != null) {
            RoomAnalysisContextDTO lockRoomContext = roomMapper.selectRoomAnalysisContext(lockBoundRoom.getId(), storeId);
            if (lockRoomContext != null) {
                // 楼栋编码仅用于业务/协议，不作为楼栋展示名（如 code=180095、name=1栋）。
                boundBuildText = formatBuildDisplayName(lockRoomContext.getBuildName(), appendUnit);
                if (lockRoomContext.getFloorNumber() != null) {
                    boundFloorText = appendUnit ? appendUnitIfAbsent(String.valueOf(lockRoomContext.getFloorNumber()), "层") : String.valueOf(lockRoomContext.getFloorNumber());
                }
            }
        }
        respVO.setLockBoundBuild(StrUtil.blankToDefault(boundBuildText, "/"));
        respVO.setLockBoundFloor(StrUtil.blankToDefault(boundFloorText, "/"));

        String buildText = boundBuildText;
        String floorText = boundFloorText;

        // 三、后台绑定房间没匹配到时，才用门锁本次上报值作为主展示。
        if (StrUtil.isBlank(buildText)) {
            buildText = reportedBuildText;
        }
        if (StrUtil.isBlank(floorText)) {
            floorText = reportedFloorText;
        }

        // 四、如果 cmd 本身没有有效值，再兜底解析 cmd1 的卡片内容权限位。
        // cmd1 这里才是 bit 掩码：cardBuildMask / cardFloorMask。
        if ((StrUtil.isBlank(buildText) || StrUtil.isBlank(floorText)) && raw != null
                && isReadablePermissionValue(raw.getCardBuildMask())
                && isReadablePermissionValue(raw.getCardFloorMask())) {
            if (StrUtil.isBlank(buildText)) {
                buildText = resolveBuildTextByMask(storeId, raw.getCardBuildMask(), appendUnit);
            }
            if (StrUtil.isBlank(floorText)) {
                floorText = resolveFloorTextByMask(storeId, raw.getCardBuildMask(), raw.getCardFloorMask(), appendUnit);
            }
        }

        // 五、最后才兜底到卡片绑定房间。
        if ((StrUtil.isBlank(buildText) || StrUtil.isBlank(floorText)) && cardRoom != null) {
            RoomAnalysisContextDTO roomContext = roomMapper.selectRoomAnalysisContext(cardRoom.getId(), storeId);
            if (roomContext != null) {
                if (StrUtil.isBlank(buildText)) {
                    buildText = formatBuildDisplayName(roomContext.getBuildName(), appendUnit);
                }
                if (StrUtil.isBlank(floorText) && roomContext.getFloorNumber() != null) {
                    floorText = appendUnit ? appendUnitIfAbsent(String.valueOf(roomContext.getFloorNumber()), "层") : String.valueOf(roomContext.getFloorNumber());
                }
            }
        }

        respVO.setBuild(StrUtil.blankToDefault(buildText, "未识别到对应的楼栋"));
        respVO.setFloor(StrUtil.blankToDefault(floorText, "未识别到对应的楼层"));

        // 六、额外判断“门锁上报楼栋楼层”和“后台绑定楼栋楼层”是否不一致。
        boolean lockBuildBindMismatch = isComparableMismatch(respVO.getLockReportedBuild(), respVO.getLockBoundBuild());
        boolean lockFloorBindMismatch = isComparableMismatch(respVO.getLockReportedFloor(), respVO.getLockBoundFloor());
        respVO.setLockBuildBindMismatch(lockBuildBindMismatch);
        respVO.setLockFloorBindMismatch(lockFloorBindMismatch);

        log.info("[卡片分析][楼栋楼层解析完成] storeId={}, cardRecordId={}, cardRoomId={}, lockBoundRoomId={}, "
                        + "cmdBuildCode={}, cmdFloorCode={}, cardBuildMask={}, cardFloorMask={}, "
                        + "reportedBuild={}, reportedFloor={}, boundBuild={}, boundFloor={}, resultBuild={}, resultFloor={}, "
                        + "lockBuildBindMismatch={}, lockFloorBindMismatch={}",
                storeId,
                cardRecord == null ? null : cardRecord.getId(),
                cardRoom == null ? null : cardRoom.getId(),
                lockBoundRoom == null ? null : lockBoundRoom.getId(),
                raw == null ? null : raw.getBuildCode(),
                raw == null ? null : raw.getFloorCode(),
                raw == null ? null : raw.getCardBuildMask(),
                raw == null ? null : raw.getCardFloorMask(),
                respVO.getLockReportedBuild(),
                respVO.getLockReportedFloor(),
                respVO.getLockBoundBuild(),
                respVO.getLockBoundFloor(),
                respVO.getBuild(),
                respVO.getFloor(),
                respVO.getLockBuildBindMismatch(),
                respVO.getLockFloorBindMismatch());
    }

    /**
     * 权限位是否可解析。
     * 00、0000、FF、FFFF 大多表示未携带/全无/无效，不应该拿去强行匹配。
     */
    private boolean isReadablePermissionValue(String hex) {
        if (StrUtil.isBlank(hex)) {
            return false;
        }
        String normalized = hex.replaceAll("[^0-9A-Fa-f]", "").toUpperCase();
        if (StrUtil.isBlank(normalized)) {
            return false;
        }
        return !normalized.matches("0+") && !normalized.matches("F+");
    }

    /**
     * 解析 cmd 中门锁上报的楼栋。
     *
     * 对齐原 lock-server：先把 buildCodeHex 按 16 进制转成数字，优先匹配后台楼栋 code；
     * 匹配不到时，再按楼栋列表下标兜底。
     */
    private String resolveReadBuildTextByCodeOrIndex(Long storeId, String buildCodeHex, boolean appendUnit) {
        BuildDO build = resolveBuildByCodeOrIndex(storeId, buildCodeHex);
        if (build == null) {
            return null;
        }
        return formatBuildDisplayName(build.getName(), appendUnit);
    }

    /**
     * 解析 cmd 中门锁上报的楼层。
     *
     * 对齐原 lock-server：floorCodeHex 是当前楼栋下的 1-based 下标，不是 bit 掩码。
     */
    private String resolveReadFloorTextByBuildCodeAndFloorIndex(Long storeId,
                                                               String buildCodeHex,
                                                               String floorIndexHex,
                                                               boolean appendUnit) {
        BuildDO build = resolveBuildByCodeOrIndex(storeId, buildCodeHex);
        if (build == null || build.getId() == null) {
            return null;
        }
        List<FloorDO> floors = floorMapper.selectListByStoreIdAndBuildId(storeId, build.getId());
        if (CollUtil.isEmpty(floors)) {
            return null;
        }
        Integer index = parseHexIndex(floorIndexHex);
        if (index == null || index < 1 || index > floors.size()) {
            return null;
        }
        FloorDO floor = floors.get(index - 1);
        if (floor == null) {
            return null;
        }
        String text = floor.getFloorNumber() == null ? floor.getName() : String.valueOf(floor.getFloorNumber());
        return StrUtil.isBlank(text) ? null : (appendUnit ? appendUnitIfAbsent(text, "层") : text);
    }

    private BuildDO resolveBuildByCodeOrIndex(Long storeId, String buildCodeHex) {
        if (storeId == null || StrUtil.isBlank(buildCodeHex)) {
            return null;
        }
        Integer codeNumber = parseHexIndex(buildCodeHex);
        if (codeNumber == null) {
            return null;
        }

        List<BuildDO> byCode = buildMapper.selectListByStoreIdAndCode(storeId, String.valueOf(codeNumber));
        if (CollUtil.isNotEmpty(byCode)) {
            return byCode.get(0);
        }

        // 兼容部分旧数据：buildCode 有时按楼栋列表 1-based 下标返回。
        return resolveBuildByIndex(storeId, buildCodeHex);
    }

    /**
     * 根据读卡上报的楼栋 bit 掩码，映射到后台实际维护的楼栋号。
     */
    private String resolveBuildTextByMask(Long storeId, String buildMaskHex, boolean appendUnit) {
        if (storeId == null || StrUtil.isBlank(buildMaskHex)) {
            return null;
        }

        List<BuildDO> builds = buildMapper.selectListByStoreId(storeId);
        if (CollUtil.isEmpty(builds)) {
            return null;
        }

        Set<Integer> selectedBits = decodeOneBasedBitMask(buildMaskHex, 8);
        if (CollUtil.isEmpty(selectedBits)) {
            return null;
        }

        List<String> names = new ArrayList<>();
        for (int i = 0; i < builds.size(); i++) {
            BuildDO build = builds.get(i);
            Integer bitNumber = parseBitNumber(build.getBitNumber());
            if (bitNumber == null) {
                // 注意：这里不能用 build.code 当 bit 位。
                // build.code 是后台展示的真实楼栋号；bit 位默认按当前门店楼栋列表顺序映射。
                bitNumber = i + 1;
            }
            if (selectedBits.contains(bitNumber)) {
                String text = formatBuildDisplayName(build.getName(), appendUnit);
                if (StrUtil.isNotBlank(text)) {
                    names.add(text);
                }
            }
        }

        return names.isEmpty() ? null : String.join("、", names);
    }

    /**
     * 根据读卡上报的楼层 bit 掩码，映射到后台当前楼栋实际维护的楼层号。
     */
    private String resolveFloorTextByMask(Long storeId, String buildMaskHex, String floorMaskHex, boolean appendUnit) {
        if (storeId == null || StrUtil.isBlank(floorMaskHex)) {
            return null;
        }

        List<BuildDO> selectedBuilds = resolveSelectedBuilds(storeId, buildMaskHex);
        if (CollUtil.isEmpty(selectedBuilds)) {
            return null;
        }

        Set<Integer> selectedFloorBits = decodeOneBasedBitMask(floorMaskHex, 16);
        if (CollUtil.isEmpty(selectedFloorBits)) {
            return null;
        }

        List<String> names = new ArrayList<>();
        for (BuildDO build : selectedBuilds) {
            if (build == null || build.getId() == null) {
                continue;
            }
            List<FloorDO> floors = floorMapper.selectListByStoreIdAndBuildId(storeId, build.getId());
            if (CollUtil.isEmpty(floors)) {
                continue;
            }

            for (int i = 0; i < floors.size(); i++) {
                FloorDO floor = floors.get(i);
                Integer bitNumber = parseBitNumber(floor.getBitNumber());
                if (bitNumber == null) {
                    bitNumber = i + 1;
                }
                if (selectedFloorBits.contains(bitNumber)) {
                    String text = floor.getFloorNumber() == null ? floor.getName() : String.valueOf(floor.getFloorNumber());
                    if (StrUtil.isBlank(text)) {
                        text = String.valueOf(bitNumber);
                    }
                    names.add(appendUnit ? appendUnitIfAbsent(text, "层") : text);
                }
            }
        }

        return names.isEmpty() ? null : String.join("、", new ArrayList<>(new LinkedHashSet<>(names)));
    }

    private List<BuildDO> resolveSelectedBuilds(Long storeId, String buildMaskHex) {
        List<BuildDO> builds = buildMapper.selectListByStoreId(storeId);
        if (CollUtil.isEmpty(builds)) {
            return Collections.emptyList();
        }

        Set<Integer> selectedBits = decodeOneBasedBitMask(buildMaskHex, 8);
        if (CollUtil.isEmpty(selectedBits)) {
            return Collections.emptyList();
        }

        List<BuildDO> result = new ArrayList<>();
        for (int i = 0; i < builds.size(); i++) {
            BuildDO build = builds.get(i);
            Integer bitNumber = parseBitNumber(build.getBitNumber());
            if (bitNumber == null) {
                // 同 resolveBuildTextByMask，不能把真实楼栋编码当 bit 位。
                bitNumber = i + 1;
            }
            if (selectedBits.contains(bitNumber)) {
                result.add(build);
            }
        }
        return result;
    }

    /**
     * 兼容旧协议：楼栋字段按十六进制下标解析。
     */
    private String resolveBuildTextByIndex(Long storeId, String buildIndexHex, boolean appendUnit) {
        if (storeId == null || StrUtil.isBlank(buildIndexHex)) {
            return null;
        }
        List<BuildDO> builds = buildMapper.selectListByStoreId(storeId);
        if (CollUtil.isEmpty(builds)) {
            return null;
        }
        Integer index = parseHexIndex(buildIndexHex);
        if (index == null || index < 1 || index > builds.size()) {
            return null;
        }
        BuildDO build = builds.get(index - 1);
        return build == null ? null : formatBuildDisplayName(build.getName(), appendUnit);
    }

    /**
     * 兼容旧协议：楼层字段按十六进制下标解析。
     */
    private String resolveFloorTextByIndex(Long storeId, String buildIndexHex, String floorIndexHex, boolean appendUnit) {
        BuildDO build = resolveBuildByIndex(storeId, buildIndexHex);
        if (build == null || build.getId() == null) {
            return null;
        }
        List<FloorDO> floors = floorMapper.selectListByStoreIdAndBuildId(storeId, build.getId());
        if (CollUtil.isEmpty(floors)) {
            return null;
        }
        Integer index = parseHexIndex(floorIndexHex);
        if (index == null || index < 1 || index > floors.size()) {
            return null;
        }
        FloorDO floor = floors.get(index - 1);
        if (floor == null) {
            return null;
        }
        String text = floor.getFloorNumber() == null ? floor.getName() : String.valueOf(floor.getFloorNumber());
        return StrUtil.isBlank(text) ? null : (appendUnit ? appendUnitIfAbsent(text, "层") : text);
    }

    private BuildDO resolveBuildByIndex(Long storeId, String buildIndexHex) {
        if (storeId == null || StrUtil.isBlank(buildIndexHex)) {
            return null;
        }
        List<BuildDO> builds = buildMapper.selectListByStoreId(storeId);
        if (CollUtil.isEmpty(builds)) {
            return null;
        }
        Integer index = parseHexIndex(buildIndexHex);
        if (index == null || index < 1 || index > builds.size()) {
            return null;
        }
        return builds.get(index - 1);
    }

    private Integer parseHexIndex(String hex) {
        if (StrUtil.isBlank(hex)) {
            return null;
        }
        String normalized = hex.replaceAll("[^0-9A-Fa-f]", "");
        if (StrUtil.isBlank(normalized)) {
            return null;
        }
        try {
            return Integer.parseUnsignedInt(normalized, 16);
        } catch (Exception ex) {
            return null;
        }
    }

    private Set<Integer> decodeOneBasedBitMask(String hex, int maxBitCount) {
        if (StrUtil.isBlank(hex)) {
            return Collections.emptySet();
        }

        String normalized = hex.replaceAll("[^0-9A-Fa-f]", "");
        if (StrUtil.isBlank(normalized)) {
            return Collections.emptySet();
        }

        try {
            int value = Integer.parseUnsignedInt(normalized, 16);
            Set<Integer> result = new LinkedHashSet<>();
            for (int i = 0; i < maxBitCount; i++) {
                if (((value >> i) & 1) == 1) {
                    result.add(i + 1);
                }
            }
            return result;
        } catch (Exception ex) {
            log.warn("[卡片分析] bit掩码解析失败 hex={}", hex, ex);
            return Collections.emptySet();
        }
    }

    private Integer parseBitNumber(String value) {
        if (StrUtil.isBlank(value)) {
            return null;
        }
        String text = value.trim();
        if (!text.matches("\\d+")) {
            return null;
        }
        try {
            int number = Integer.parseInt(text);
            return number > 0 ? number : null;
        } catch (Exception ex) {
            return null;
        }
    }

    private String appendUnitIfAbsent(String text, String unit) {
        if (StrUtil.isBlank(text)) {
            return text;
        }
        return text.endsWith(unit) ? text : text + unit;
    }

    /**
     * 楼栋展示统一使用 h_build.name，不再把 h_build.code（业务自动生成编码）拼上“栋”。
     * 名称是纯数字时追加单位；“1栋”“A座”“星裕楼”等自带语义的名称原样保留。
     * 名称未配置时宁可返回空，也不能误导为“180095栋”。
     */
    private String formatBuildDisplayName(String buildName, boolean appendUnit) {
        String name = StrUtil.trimToNull(buildName);
        if (name == null) {
            return null;
        }
        return appendUnit && name.matches("[0-9]+") ? name + "栋" : name;
    }

    /**
     * 房间存在时，卡片权限楼栋/楼层取房间所属楼栋楼层。
     */
    private void fillRoomCardInfo(CardAnalysisRespVO respVO, RoomAnalysisContextDTO roomContext) {
        if (roomContext == null) {
            return;
        }

        if (roomContext.getFloorNumber() != null) {
            respVO.setCardFloor(roomContext.getFloorNumber() + "层");
        }

        String buildName = formatBuildDisplayName(roomContext.getBuildName(), true);
        if (StrUtil.isNotBlank(buildName)) {
            respVO.setCardBuild(buildName);
        }
    }

    private void fillRoomNameAndEndTime(CardAnalysisRespVO respVO,
                                        RoomDO room,
                                        CardRecordDO cardRecord,
                                        LiveOrderDO liveOrder) {
        String roomNo = resolveRoomNo(room);
        String roomAlias = resolveRoomAlias(room);

        respVO.setRoomNo(roomNo);
        respVO.setRoomAlias(roomAlias);

        if (Objects.equals(cardRecord.getStatus(), 3)) {
            respVO.setRoomName("/");
            respVO.setRoomAlias("/");
            respVO.setRoomNo("/");
        } else {
            // 兼容旧字段：roomName 继续放卡片绑定房间的“别名”，前端展示时改为“房间别名”。
            respVO.setRoomName(roomAlias);

            if (liveOrder != null) {
                if (Objects.equals(liveOrder.getStatus(), 2)) {
                    respVO.setRoomName(roomAlias + " （已退房）");
                    respVO.setRoomAlias(roomAlias + " （已退房）");
                }
                if (Objects.equals(liveOrder.getStatus(), 1)) {
                    respVO.setRoomName(roomAlias);
                    respVO.setRoomAlias(roomAlias);
                }
            }
        }

        if (liveOrder != null && liveOrder.getLiveOutAt() != null) {
            respVO.setEndTime(LIVE_OUT_TIME_FORMATTER.format(liveOrder.getLiveOutAt()));
        } else {
            respVO.setEndTime("/");
        }
    }

    /**
     * 房间不存在时，旧逻辑会额外根据卡片类型解析权限。
     */
    private void fillCardPermission(CardAnalysisRespVO respVO, CardRecordDO cardRecord) {
        String cardType = cardRecord.getCardType();
        if (StrUtil.isBlank(cardType)) {
            return;
        }

        if (cardType.contains("全通卡")) {
            respVO.setCardFloor("所有楼层权限");
            respVO.setCardBuild("所有楼栋权限");
            return;
        }

        if (cardType.contains("楼层卡")) {
            fillFloorCardPermission(respVO, cardRecord);
            return;
        }

        if (cardType.contains("楼栋卡")) {
            fillBuildCardPermission(respVO, cardRecord);
        }
    }

    private void fillFloorCardPermission(CardAnalysisRespVO respVO, CardRecordDO cardRecord) {
        if (StrUtil.isBlank(cardRecord.getFloorArr())) {
            return;
        }

        List<Long> buildIds = new ArrayList<>();
        List<Long> floorIds = new ArrayList<>();

        String[] floorArr = cardRecord.getFloorArr().split(",");
        for (String item : floorArr) {
            if (StrUtil.isBlank(item) || !item.contains("-")) {
                continue;
            }

            String[] arr = item.split("-");
            if (arr.length < 2) {
                continue;
            }

            buildIds.add(Long.parseUnsignedLong(arr[0]));
            floorIds.add(Long.parseUnsignedLong(arr[1]));
        }

        if (CollUtil.isEmpty(buildIds) && CollUtil.isEmpty(floorIds)) {
            return;
        }

        Map<Long, BuildDO> buildMap = buildMapper.selectBatchIds(buildIds)
                .stream()
                .collect(Collectors.toMap(BuildDO::getId, item -> item, (a, b) -> a));

        Map<Long, FloorDO> floorMap = floorMapper.selectBatchIds(floorIds)
                .stream()
                .collect(Collectors.toMap(FloorDO::getId, item -> item, (a, b) -> a));

        List<String> buildNames = new ArrayList<>();
        List<Integer> floorNumberList = new ArrayList<>();

        for (int i = 0; i < buildIds.size(); i++) {
            BuildDO build = buildMap.get(buildIds.get(i));
            FloorDO floor = floorMap.get(floorIds.get(i));

            if (build != null) {
                String buildName = formatBuildDisplayName(build.getName(), true);
                if (StrUtil.isNotBlank(buildName)) {
                    buildNames.add(buildName);
                }
            }
            if (floor != null && floor.getFloorNumber() != null) {
                floorNumberList.add(floor.getFloorNumber());
            }
        }

        buildNames = new ArrayList<>(new LinkedHashSet<>(buildNames));
        floorNumberList = new ArrayList<>(new LinkedHashSet<>(floorNumberList));

        respVO.setCardBuild(String.join("、", buildNames));
        respVO.setCardFloor(joinIntegerList(floorNumberList));
    }

    private void fillBuildCardPermission(CardAnalysisRespVO respVO, CardRecordDO cardRecord) {
        if (StrUtil.isBlank(cardRecord.getBuildArr())) {
            return;
        }

        List<Long> buildIds = Arrays.stream(cardRecord.getBuildArr().split(","))
                .filter(StrUtil::isNotBlank)
                .map(Long::parseUnsignedLong)
                .collect(Collectors.toList());

        if (CollUtil.isEmpty(buildIds)) {
            return;
        }

        Map<Long, BuildDO> buildMap = buildMapper.selectBatchIds(buildIds)
                .stream()
                .collect(Collectors.toMap(BuildDO::getId, item -> item, (a, b) -> a));

        List<String> buildNames = new ArrayList<>();
        for (Long buildId : buildIds) {
            BuildDO build = buildMap.get(buildId);
            if (build != null) {
                String buildName = formatBuildDisplayName(build.getName(), true);
                if (StrUtil.isNotBlank(buildName)) {
                    buildNames.add(buildName);
                }
            }
        }

        buildNames = new ArrayList<>(new LinkedHashSet<>(buildNames));

        respVO.setCardFloor("/");
        respVO.setCardBuild(String.join("、", buildNames));
    }

    private String joinIntegerList(List<Integer> list) {
        if (CollUtil.isEmpty(list)) {
            return "";
        }
        return list.stream()
                .map(String::valueOf)
                .collect(Collectors.joining(","));
    }

    /**
     * 房间不存在时，保持旧逻辑：
     * - 未过期：使用原状态；
     * - 已过期：状态改为 3 已失效。
     */
    private void refreshCardStatusWhenRoomNotExists(CardAnalysisRespVO respVO,
                                                    CardRecordDO cardRecord,
                                                    CardRawParseDTO raw) {
        String cardUtcTime = LockUtil5.reverseTimeConverter(raw.getCardUtcTimeStr());

        if (isAfterNow(cardUtcTime)) {
            respVO.setStatus(cardRecord.getStatus());
        } else {
            respVO.setStatus(3);
            cardRecordMapper.updateCardStatus(cardRecord.getId(), 3);
        }
    }

    /**
     * 房间存在时，保持旧逻辑：
     * - 未过期：使用原状态；
     * - 已过期且 cardUtcTimeStr = 00000000：状态改为 3，cardUtcTime 返回 FF；
     * - 已过期且不是 00000000：状态改为 0。
     */
    private void refreshCardStatusWhenRoomExists(CardAnalysisRespVO respVO,
                                                 CardRecordDO cardRecord,
                                                 CardRawParseDTO raw) {
        String cardUtcTime = LockUtil5.reverseTimeConverter(raw.getCardUtcTimeStr());

        if (isAfterNow(cardUtcTime)) {
            respVO.setStatus(cardRecord.getStatus());
            return;
        }

        if (raw.getCardUtcTimeStr().contains("00000000")) {
            respVO.setStatus(3);
            respVO.setCardUtcTime("FF");
            cardRecordMapper.updateCardStatus(cardRecord.getId(), 3);
        } else {
            respVO.setStatus(0);
            cardRecordMapper.updateCardStatus(cardRecord.getId(), 0);
        }
    }

    /**
     * 保留你原来的 DateUtils.isAfterNow(String) 判断习惯。
     *
     * 如果你的项目中 DateUtils.isAfterNow(String) 仍然存在，可以直接替换成：
     * return DateUtils.isAfterNow(timeText);
     */
    private boolean isAfterNow(String timeText) {
        if (StrUtil.isBlank(timeText) || "/".equals(timeText) || "FF".equalsIgnoreCase(timeText)) {
            return false;
        }

        try {
            LocalDateTime time = LocalDateTime.parse(timeText, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
            return time.isAfter(LocalDateTime.now());
        } catch (Exception ex) {
            try {
                LocalDateTime time = LocalDateTime.parse(timeText, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
                return time.isAfter(LocalDateTime.now());
            } catch (Exception ignore) {
                log.warn("[卡片分析] 有效期解析失败 timeText={}", timeText);
                return false;
            }
        }
    }



    /**
     * 删卡
     *
     * 保持原有业务行为：
     * 1. 获取 storeId、cardNumber；
     * 2. 根据 storeId + cardNumber 查询当前门店最新一条制卡记录；
     * 3. 如果存在，则更新 status = 3；
     * 4. 生成写卡器需要的 JSON 指令；
     * 5. 返回给前端。
     *
     * 注意：
     * 这里只是生成写卡指令，并不是后端直接操作发卡器。
     * 真正写卡动作仍然由前端调用本地发卡器服务完成。
     *
     * @param reqVO 删卡请求
     * @return 写卡器指令 JSON
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public JSONObject deleteProductionCard(HCardRecordDeleteReqVO reqVO) {
        // 1. 请求参数不能为空
        if (reqVO == null) {
            throw exception(ErrorCodeConstants.WRITE_CARD_REQ_REQUIRED);
        }

        // 2. 门店ID不能为空
        Long storeId = reqVO.getStoreId();
        if (storeId == null) {
            throw exception(ErrorCodeConstants.STORE_ID_REQUIRED);
        }

        // 3. 卡号不能为空，并做去空处理
        String cardNumber = reqVO.getCardNumber();
        if (cardNumber != null) {
            cardNumber = cardNumber.trim();
            reqVO.setCardNumber(cardNumber);
        }

        if (cardNumber == null || cardNumber.isEmpty()) {
            throw exception(WRITE_CARD_CARD_NUMBER_REQUIRED);
        }

        log.info("[deleteProductionCard][开始删卡，storeId={}, cardNumber={}]", storeId, cardNumber);

        // 4. 根据 门店ID + 卡号 查询当前门店最新一条制卡记录
        CardRecordDO latestCardRecord = hCardRecordMapper.selectLatestByStoreIdAndCardNumber(storeId, cardNumber);

        // 5. 如果查到制卡记录，则把状态更新为已失效：3
        if (latestCardRecord != null) {
            int updateCount = hCardRecordMapper.updateStatusByIdAndStoreId(
                    latestCardRecord.getId(),
                    storeId,
                    CardRecordStatusConstants.INVALID
            );

            log.info(
                    "[deleteProductionCard][已更新卡记录状态为已失效，storeId={}, cardNumber={}, recordId={}, updateCount={}]",
                    storeId,
                    cardNumber,
                    latestCardRecord.getId(),
                    updateCount
            );

            // 这里建议加保护，防止查出来了但更新失败
            if (updateCount <= 0) {
                throw exception(ErrorCodeConstants.WRITE_CARD_DELETE_FAILED);
            }
        } else {
            log.info(
                    "[deleteProductionCard][当前门店未查询到对应制卡记录，不更新数据库状态，storeId={}, cardNumber={}]",
                    storeId,
                    cardNumber
            );
        }

        // 6. 设置创建时间，保持你原有逻辑
        reqVO.setCreateTime(LocalDateTime.now());

        // 7. 生成删卡写卡指令
        StoreDO store = getStoreForWriteCardConfig(storeId);
        JSONObject result = buildDeleteCardCommand(store);

        log.info("[deleteProductionCard][删卡指令生成完成，storeId={}, cardNumber={}, result={}]",
                storeId,
                cardNumber,
                result
        );

        return result;
    }

    /**
     * 构建删卡写卡器指令
     *
     * 返回格式保持和旧接口完全一致：
     *
     * {
     *   "type": "writecard",
     *   "data": [
     *     {
     *       "sector": h_store.cardSector,
     *       "data": [
     *         "00000000000000000000000000000000",
     *         "00000000000000000000000000000000",
     *         "00000000000000000000000000000000"
     *       ],
     *       "sector_pwd": h_store.cardSectorPwd
     *     }
     *   ]
     * }
     *
     * @return 写卡器指令 JSON
     */
    private JSONObject buildDeleteCardCommand(StoreDO store) {
        List<String> cmdList = new ArrayList<>();
        cmdList.add(DELETE_CARD_EMPTY_BLOCK);
        cmdList.add(DELETE_CARD_EMPTY_BLOCK);
        cmdList.add(DELETE_CARD_EMPTY_BLOCK);

        JSONObject sectorObject = new JSONObject();
        sectorObject.put("sector", CardWriteConfigUtil.resolveCardSector(store));
        sectorObject.put("data", cmdList);
        sectorObject.put("sector_pwd", CardWriteConfigUtil.resolveCardSectorPwd(store));

        JSONArray dataArray = new JSONArray();
        dataArray.add(sectorObject);

        JSONObject result = new JSONObject();
        result.put("type", WRITE_CARD_TYPE);
        result.put("data", dataArray);

        return result;
    }





    /**
     * 制作通卡
     *
     * 支持：
     * 1. 楼层卡
     * 2. 楼栋卡
     * 3. 全通卡
     *
     * 核心安全要求：
     * 所有楼栋、楼层、制卡记录都必须绑定当前 storeId。
     *
     * @param reqVO 请求参数
     * @return 写卡器 JSON 指令
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public JSONObject generalCard(GeneralCardReqVO reqVO) {
        long startTime = System.currentTimeMillis();

        // 用于串联一次完整制通卡日志，方便后续排查
        String traceId = "GENERAL-CARD-" + System.currentTimeMillis();

        log.info("[制通卡][{}][开始] 收到制通卡请求", traceId);

        validateGeneralCardReq(reqVO);

        Long storeId = reqVO.getStoreId();
        String cardType = StrUtil.trim(reqVO.getCardType());
        String cardNumber = StrUtil.trim(reqVO.getCardNumber());
        String validTimeStr = StrUtil.trim(reqVO.getValidTimeStr());
        String permission = StrUtil.trim(reqVO.getPermission());
        Boolean deleteCard = Boolean.TRUE.equals(reqVO.getDeleteCard());

        log.info(
                "[制通卡][{}][参数解析完成] storeId={}, cardType={}, cardNumber={}, validTimeStr={}, permission={}, deleteCard={}, floor={}, build={}",
                traceId,
                storeId,
                cardType,
                maskCardNumber(cardNumber),
                validTimeStr,
                permission,
                deleteCard,
                reqVO.getFloor(),
                reqVO.getBuild()
        );

        // 1. 查询门店
        log.info(
                "[制通卡][{}][门店查询开始] storeId={}",
                traceId,
                storeId
        );

        StoreDO store = storeMapper.selectById(storeId);

        if (store == null) {
            log.warn(
                    "[制通卡][{}][门店查询失败] 门店不存在，storeId={}, cardType={}, cardNumber={}",
                    traceId,
                    storeId,
                    cardType,
                    maskCardNumber(cardNumber)
            );
            throw exception(CARD_RECORD_STORE_NOT_EXISTS);
        }

        log.info(
                "[制通卡][{}][门店查询成功] storeId={}, storeName={}, storeCode={}, baseIdGeneral={}, baseIdFloor={}, baseIdBuild={}",
                traceId,
                store.getId(),
                store.getName(),
                store.getCode(),
                store.getBaseIdGeneral(),
                store.getBaseIdFloor(),
                store.getBaseIdBuild()
        );

        // 这里如果你们系统有“当前用户是否有权限访问该门店”的校验，建议也加上
        // validateStorePermission(storeId);

        if (StrUtil.isBlank(store.getCode())) {
            log.warn(
                    "[制通卡][{}][门店编码校验失败] 门店编码为空，storeId={}, storeName={}",
                    traceId,
                    storeId,
                    store.getName()
            );
            throw exception(CARD_RECORD_STORE_CODE_EMPTY);
        }

        log.info(
                "[制通卡][{}][门店编码校验通过] storeId={}, storeCode={}",
                traceId,
                storeId,
                store.getCode()
        );

        // 2. 校验有效期格式
        log.info(
                "[制通卡][{}][有效期解析开始] storeId={}, cardNumber={}, validTimeStr={}",
                traceId,
                storeId,
                maskCardNumber(cardNumber),
                validTimeStr
        );

        LocalDateTime validTime = parseValidTime(validTimeStr);

        log.info(
                "[制通卡][{}][有效期解析成功] storeId={}, cardNumber={}, validTime={}",
                traceId,
                storeId,
                maskCardNumber(cardNumber),
                validTime
        );

        // 3. 初始化制卡记录
        CardRecordDO record = new CardRecordDO();
        record.setStoreId(storeId);
        record.setCardType(normalizeRecordCardType(cardType));
        record.setCardNumber(cardNumber);
        record.setPermission(normalizeRecordPermission(permission, cardType));
        record.setType(CARD_SOURCE_WRITE_CARD);
        // 写卡器发卡不写备注，备注只保留给 C 端客人自助续卡。
        record.setRemark(null);
        record.setValidTime(validTime);

        log.info(
                "[制通卡][{}][制卡记录初始化完成] storeId={}, cardType={}, cardNumber={}, permission={}, type={}, validTime={}",
                traceId,
                record.getStoreId(),
                record.getCardType(),
                maskCardNumber(record.getCardNumber()),
                record.getPermission(),
                record.getType(),
                record.getValidTime()
        );

        String cmdStr;

        // 4. 根据卡类型生成不同指令
        if (cardType.contains("楼层卡")) {
            log.info(
                    "[制通卡][{}][进入楼层卡分支] storeId={}, cardNumber={}, floor={}, deleteCard={}",
                    traceId,
                    storeId,
                    maskCardNumber(cardNumber),
                    reqVO.getFloor(),
                    deleteCard
            );

            cmdStr = buildFloorCardCommand(reqVO, store, record, deleteCard);

            log.info(
                    "[制通卡][{}][楼层卡指令生成完成] storeId={}, cardNumber={}, floor={}, baseId={}",
                    traceId,
                    storeId,
                    maskCardNumber(cardNumber),
                    reqVO.getFloor(),
                    record.getBaseId()

            );

        } else if (cardType.contains("楼栋卡")) {
            log.info(
                    "[制通卡][{}][进入楼栋卡分支] storeId={}, cardNumber={}, build={}, deleteCard={}",
                    traceId,
                    storeId,
                    maskCardNumber(cardNumber),
                    reqVO.getBuild(),
                    deleteCard
            );

            cmdStr = buildBuildCardCommand(reqVO, store, record, deleteCard);

            log.info(
                    "[制通卡][{}][楼栋卡指令生成完成] storeId={}, cardNumber={}, build={}, baseId={}",
                    traceId,
                    storeId,
                    maskCardNumber(cardNumber),
                    reqVO.getBuild(),
                    record.getBaseId()
            );

        } else if (cardType.contains("全通卡")) {
            log.info(
                    "[制通卡][{}][进入全通卡分支] storeId={}, cardNumber={}, deleteCard={}",
                    traceId,
                    storeId,
                    maskCardNumber(cardNumber),
                    deleteCard
            );

            cmdStr = buildGeneralCardCommand(reqVO, store, record, deleteCard);

            log.info(
                    "[制通卡][{}][全通卡指令生成完成] storeId={}, cardNumber={}, baseId={}",
                    traceId,
                    storeId,
                    maskCardNumber(cardNumber),
                    record.getBaseId()

            );

        } else {
            log.warn(
                    "[制通卡][{}][失败] 不支持的卡类型，storeId={}, cardType={}, cardNumber={}",
                    traceId,
                    storeId,
                    cardType,
                    maskCardNumber(cardNumber)
            );
            throw exception(CARD_RECORD_UNSUPPORTED_CARD_TYPE);
        }

        // 5. 指令长度校验
        int cmdLength = StrUtil.length(cmdStr);

        log.info(
                "[制通卡][{}][指令生成结果] storeId={}, cardType={}, cardNumber={}, cmdLength={}, cmd={}",
                traceId,
                storeId,
                cardType,
                maskCardNumber(cardNumber),
                cmdLength,
                cmdStr
        );

        if (cmdLength != 40) {
            log.warn(
                    "[制通卡][{}][失败] 指令长度错误，storeId={}, cardType={}, cardNumber={}, expectedLength=40, actualLength={}, cmd={}",
                    traceId,
                    storeId,
                    cardType,
                    maskCardNumber(cardNumber),
                    cmdLength,
                    cmdStr
            );
            throw exception(CARD_RECORD_COMMAND_LENGTH_ERROR);
        }

        log.info(
                "[制通卡][{}][指令长度校验通过] storeId={}, cardType={}, cardNumber={}, cmdLength={}",
                traceId,
                storeId,
                cardType,
                maskCardNumber(cardNumber),
                cmdLength
        );

        // 6. 构建写卡器 JSON
        log.info(
                "[制通卡][{}][写卡JSON构建开始] storeId={}, cardType={}, cardNumber={}",
                traceId,
                storeId,
                cardType,
                maskCardNumber(cardNumber)
        );

        JSONObject writeCardJson = buildWriteCardJson(cmdStr, store);

        log.info(
                "[制通卡][{}][写卡JSON构建完成] storeId={}, cardType={}, cardNumber={}, writeCardJson={}",
                traceId,
                storeId,
                cardType,
                maskCardNumber(cardNumber),
                writeCardJson
        );

        // 7. 保存制卡记录
        log.info(
                "[制通卡][{}][制卡记录保存开始] storeId={}, cardType={}, cardNumber={}, baseId={}, permission={}, validTime={}, cmdLength={}",
                traceId,
                storeId,
                cardType,
                maskCardNumber(cardNumber),
                record.getBaseId(),
                permission,
                validTime,
                cmdLength
        );

        saveCardRecord(record, cmdStr, writeCardJson);
        // 仅返回前端用于回传定位；不能将 recordId 一并下发给本地发卡器。
        writeCardJson.put("recordId", record.getId());

        log.info(
                "[制通卡][{}][制卡记录保存完成] storeId={}, cardType={}, cardNumber={}, recordId={}, baseId={}, status={}, cmdLength={}",
                traceId,
                storeId,
                cardType,
                maskCardNumber(cardNumber),
                record.getId(),
                record.getBaseId(),
                record.getStatus(),
                cmdLength
        );

        long cost = System.currentTimeMillis() - startTime;

        log.info(
                "[制通卡][{}][指令生成成功，待实际写卡确认] storeId={}, cardType={}, cardNumber={}, recordId={}, baseId={}, cmdLength={}, recordStatus={}, cost={}ms",
                traceId,
                storeId,
                cardType,
                maskCardNumber(cardNumber),
                record.getId(),
                record.getBaseId(),
                cmdStr.length(),
                CARD_STATUS_PENDING_WRITE,
                cost
        );

        return writeCardJson;
    }

    /**
     * 制作楼层卡指令
     *
     * 楼层卡参数格式：
     * floor = buildId-floorId,buildId-floorId
     *
     * 示例：
     * floor = 23-468,23-469
     *
     * 安全要求：
     * 1. buildId 必须属于当前 storeId；
     * 2. floorId 必须属于当前 storeId；
     * 3. floorId 必须属于对应 buildId；
     * 4. 楼层卡只能选择同一栋楼的楼层。
     */
    private String buildFloorCardCommand(GeneralCardReqVO reqVO,
                                         StoreDO store,
                                         CardRecordDO record,
                                         Boolean deleteCard) {
        Long storeId = reqVO.getStoreId();

        if (StrUtil.isBlank(reqVO.getFloor())) {
            throw exception(CARD_RECORD_FLOOR_REQUIRED);
        }

        String floorParam = StrUtil.trim(reqVO.getFloor());

        log.info("[制通卡][楼层卡] 开始计算楼层权限 storeId={}, floor={}", storeId, floorParam);

        record.setFloorArr(floorParam);

        List<BuildDO> allBuildList = buildMapper.selectListByStoreId(storeId);
        if (CollUtil.isEmpty(allBuildList)) {
            log.info("[制通卡][楼层卡][失败] 当前门店没有楼栋 storeId={}", storeId);
            throw exception(CARD_RECORD_BUILD_NOT_EXISTS);
        }

        Map<Long, BuildDO> selectedBuildMap = new LinkedHashMap<>();
        Map<Long, FloorDO> selectedFloorMap = new LinkedHashMap<>();

        String[] floorArr = floorParam.split(",");
        for (String item : floorArr) {
            if (StrUtil.isBlank(item) || !item.contains("-")) {
                throw exception(CARD_RECORD_FLOOR_FORMAT_ERROR);
            }

            String[] arr = item.split("-");
            if (arr.length != 2) {
                throw exception(CARD_RECORD_FLOOR_FORMAT_ERROR);
            }

            Long buildId = parseLong(arr[0], CARD_RECORD_FLOOR_FORMAT_ERROR);
            Long floorId = parseLong(arr[1], CARD_RECORD_FLOOR_FORMAT_ERROR);

            // 1. 楼栋必须属于当前门店
            BuildDO build = buildMapper.selectByIdAndStoreId(buildId, storeId);
            if (build == null) {
                log.info("[制通卡][楼层卡][失败] 楼栋不存在或不属于当前门店 storeId={}, buildId={}",
                        storeId, buildId);
                throw exception(CARD_RECORD_BUILD_NOT_EXISTS);
            }

            // 2. 楼层必须属于当前门店
            FloorDO floor = floorMapper.selectByIdAndStoreId(floorId, storeId);
            if (floor == null) {
                log.info("[制通卡][楼层卡][失败] 楼层不存在或不属于当前门店 storeId={}, floorId={}",
                        storeId, floorId);
                throw exception(CARD_RECORD_FLOOR_NOT_EXISTS);
            }

            // 3. 楼层必须属于当前楼栋
            if (!Objects.equals(floor.getBuildId(), buildId)) {
                log.info("[制通卡][楼层卡][失败] 楼层不属于当前楼栋 storeId={}, buildId={}, floorId={}, floorBuildId={}",
                        storeId, buildId, floorId, floor.getBuildId());
                throw exception(CARD_RECORD_FLOOR_NOT_BELONG_BUILD);
            }

            if (StrUtil.isBlank(build.getCode())) {
                log.info("[制通卡][楼层卡][失败] 楼栋编码为空 storeId={}, buildId={}", storeId, buildId);
                throw exception(CARD_RECORD_BUILD_CODE_EMPTY);
            }

            if (floor.getFloorNumber() == null) {
                log.info("[制通卡][楼层卡][失败] 楼层编号为空 storeId={}, floorId={}", storeId, floorId);
                throw exception(CARD_RECORD_FLOOR_NUMBER_EMPTY);
            }

            selectedBuildMap.put(build.getId(), build);
            selectedFloorMap.put(floor.getId(), floor);
        }

        if (selectedBuildMap.isEmpty() || selectedFloorMap.isEmpty()) {
            throw exception(CARD_RECORD_FLOOR_FORMAT_ERROR);
        }

        // 4. 楼层卡只能选择单栋楼。这里必须按 buildId 判断，不能按 build.code 判断。
        if (selectedBuildMap.size() != 1) {
            log.info("[制通卡][楼层卡][失败] 选择了多栋楼 storeId={}, selectedBuildIds={}",
                    storeId, selectedBuildMap.keySet());
            throw exception(CARD_RECORD_FLOOR_ONLY_ONE_BUILD);
        }

        BuildDO selectedBuild = selectedBuildMap.values().iterator().next();
        Long selectedBuildId = selectedBuild.getId();

        // 5. A4 楼层卡的楼栋/楼层字段是 bit 掩码，必须使用后台维护的 bitNumber。
        //    不能使用 build.code / floorNumber 重新压缩计算，否则 2 楼在当前楼栋只有一个楼层时会被误写成 0001，
        //    门锁实际配置为 02 时刷卡就会报楼层标识错误。
        String buildNum = buildBuildBitMask(storeId, allBuildList, Collections.singleton(selectedBuildId));
        List<FloorDO> allFloorList = floorMapper.selectListByStoreIdAndBuildId(storeId, selectedBuildId);
        String floorNum = buildFloorBitMask(storeId, selectedBuildId, allFloorList, selectedFloorMap.keySet());

        log.info("[制通卡][楼层卡] 权限bit计算完成 storeId={}, buildId={}, buildCode={}, buildBitNumber={}, selectedFloorIds={}, buildNum={}, floorNum={}",
                storeId,
                selectedBuildId,
                selectedBuild.getCode(),
                selectedBuild.getBitNumber(),
                selectedFloorMap.keySet(),
                buildNum,
                floorNum);

        String baseId = resolveBaseIdFloor(store, deleteCard);

        String functionMode = resolveFloorFunctionMode(reqVO.getPermission());

        String cmdStr = buildCommand(
                baseId,
                reqVO.getValidTimeStr(),
                buildNum,
                floorNum,
                functionMode,
                reqVO.getCardNumber(),
                store.getCode()
        );

        record.setBaseId(baseId);

        log.info("[制通卡][楼层卡] 指令生成完成 storeId={}, buildNum={}, floorNum={}, functionMode={}, baseId={}",
                storeId, buildNum, floorNum, functionMode, baseId);

        return cmdStr;
    }

    /**
     * 计算 A4 楼栋权限 bit 掩码。
     *
     * 关键说明：
     * 1. A4 指令中的楼栋字段只有 1B，它不是 h_build.code；
     * 2. h_build.code 是后台展示/业务编码，可能是 676571 这种 6 位编码；
     * 3. 真正能写进 A4 的是 1~8 的 bit 位号，优先使用 h_build.bit_number；
     * 4. bit_number 是协议持久化配置，禁止在制卡时按列表顺序临时推导；缺失即失败。
     */
    private String buildBuildBitMask(Long storeId,
                                    List<BuildDO> allBuildList,
                                    Set<Long> selectedBuildIds) {
        if (CollUtil.isEmpty(allBuildList) || CollUtil.isEmpty(selectedBuildIds)) {
            log.info("[制通卡][楼栋bit计算失败] 数据为空 storeId={}, allBuildSize={}, selectedBuildIds={}",
                    storeId, allBuildList == null ? 0 : allBuildList.size(), selectedBuildIds);
            throw exception(CARD_RECORD_BUILD_NOT_EXISTS);
        }

        Map<Long, Integer> buildBitMap = new LinkedHashMap<>();
        Set<Integer> usedBits = new LinkedHashSet<>();

        for (int i = 0; i < allBuildList.size(); i++) {
            BuildDO build = allBuildList.get(i);
            if (build == null || build.getId() == null) {
                continue;
            }

            Integer bitNumber = parseBitNumber(build.getBitNumber());
            if (bitNumber == null) {
                log.error("[制通卡][楼栋bit计算失败] 楼栋bitNumber未配置或非法，禁止按列表顺序兜底 storeId={}, buildId={}, buildCode={}, rawBitNumber={}",
                        storeId, build.getId(), build.getCode(), build.getBitNumber());
                throw exception(CARD_RECORD_BUILD_CODE_FORMAT_ERROR);
            }

            validateProtocolBitNumber("楼栋", storeId, build.getId(), build.getCode(), bitNumber, 8,
                    CARD_RECORD_BUILD_CODE_FORMAT_ERROR);
            if (!usedBits.add(bitNumber)) {
                log.info("[制通卡][楼栋bit计算失败] 楼栋bitNumber重复 storeId={}, buildId={}, buildCode={}, bitNumber={}",
                        storeId, build.getId(), build.getCode(), bitNumber);
                throw exception(CARD_RECORD_BUILD_CODE_FORMAT_ERROR);
            }

            buildBitMap.put(build.getId(), bitNumber);
        }

        List<Integer> selectedBits = new ArrayList<>();
        for (Long buildId : selectedBuildIds) {
            Integer bitNumber = buildBitMap.get(buildId);
            if (bitNumber == null) {
                log.info("[制通卡][楼栋bit计算失败] 选中楼栋不在当前门店楼栋列表中 storeId={}, buildId={}, selectedBuildIds={}",
                        storeId, buildId, selectedBuildIds);
                throw exception(CARD_RECORD_BUILD_NOT_EXISTS);
            }
            selectedBits.add(bitNumber);
        }

        String mask = toProtocolBitMaskHex(selectedBits, 8, 2, CARD_RECORD_BUILD_CODE_FORMAT_ERROR);
        log.info("[制通卡][楼栋bit计算完成] storeId={}, selectedBuildIds={}, selectedBits={}, mask={}",
                storeId, selectedBuildIds, selectedBits, mask);
        return mask;
    }

    /**
     * 计算 A4 楼层权限 bit 掩码。
     *
     * 关键说明：
     * 1. A4 指令中的楼层字段是 2B bit 掩码，不是 h_floor.floor_number；
     * 2. 必须优先使用 h_floor.bit_number，这个值要和门锁 A2-0x06 设置的楼层标识保持一致；
     * 3. bit_number 是协议持久化配置，禁止在制卡时按真实楼层号或列表顺序临时推导；缺失即失败。
     */
    private String buildFloorBitMask(Long storeId,
                                     Long buildId,
                                     List<FloorDO> allFloorList,
                                     Set<Long> selectedFloorIds) {
        if (CollUtil.isEmpty(allFloorList) || CollUtil.isEmpty(selectedFloorIds)) {
            log.info("[制通卡][楼层bit计算失败] 数据为空 storeId={}, buildId={}, allFloorSize={}, selectedFloorIds={}",
                    storeId, buildId, allFloorList == null ? 0 : allFloorList.size(), selectedFloorIds);
            throw exception(CARD_RECORD_FLOOR_NOT_EXISTS);
        }

        Map<Long, Integer> floorBitMap = new LinkedHashMap<>();
        Set<Integer> usedBits = new LinkedHashSet<>();

        for (int i = 0; i < allFloorList.size(); i++) {
            FloorDO floor = allFloorList.get(i);
            if (floor == null || floor.getId() == null) {
                continue;
            }

            Integer bitNumber = parseBitNumber(floor.getBitNumber());
            if (bitNumber == null) {
                log.error("[制通卡][楼层bit计算失败] 楼层bitNumber未配置或非法，禁止按真实楼层号/列表顺序兜底 storeId={}, buildId={}, floorId={}, floorNumber={}, rawBitNumber={}",
                        storeId, buildId, floor.getId(), floor.getFloorNumber(), floor.getBitNumber());
                throw exception(CARD_RECORD_FLOOR_NUMBER_FORMAT_ERROR);
            }

            validateProtocolBitNumber("楼层", storeId, floor.getId(), String.valueOf(floor.getFloorNumber()), bitNumber, 16,
                    CARD_RECORD_FLOOR_NUMBER_FORMAT_ERROR);
            if (!usedBits.add(bitNumber)) {
                log.info("[制通卡][楼层bit计算失败] 同一楼栋下楼层bitNumber重复 storeId={}, buildId={}, floorId={}, floorNumber={}, bitNumber={}",
                        storeId, buildId, floor.getId(), floor.getFloorNumber(), bitNumber);
                throw exception(CARD_RECORD_FLOOR_NUMBER_FORMAT_ERROR);
            }

            floorBitMap.put(floor.getId(), bitNumber);
        }

        List<Integer> selectedBits = new ArrayList<>();
        for (Long floorId : selectedFloorIds) {
            Integer bitNumber = floorBitMap.get(floorId);
            if (bitNumber == null) {
                log.info("[制通卡][楼层bit计算失败] 选中楼层不在当前楼栋楼层列表中 storeId={}, buildId={}, floorId={}, selectedFloorIds={}",
                        storeId, buildId, floorId, selectedFloorIds);
                throw exception(CARD_RECORD_FLOOR_NOT_EXISTS);
            }
            selectedBits.add(bitNumber);
        }

        String mask = toProtocolBitMaskHex(selectedBits, 16, 4, CARD_RECORD_FLOOR_NUMBER_FORMAT_ERROR);
        log.info("[制通卡][楼层bit计算完成] storeId={}, buildId={}, selectedFloorIds={}, selectedBits={}, mask={}",
                storeId, buildId, selectedFloorIds, selectedBits, mask);
        return mask;
    }


    private void validateProtocolBitNumber(String type,
                                           Long storeId,
                                           Long sourceId,
                                           String displayCode,
                                           Integer bitNumber,
                                           int maxBit,
                                           ErrorCode errorCode) {
        if (bitNumber == null || bitNumber < 1 || bitNumber > maxBit) {
            log.info("[制通卡][{}bit计算失败] bitNumber超出协议范围 storeId={}, sourceId={}, displayCode={}, bitNumber={}, allowRange=1~{}",
                    type, storeId, sourceId, displayCode, bitNumber, maxBit);
            throw exception(errorCode);
        }
    }

    private String toProtocolBitMaskHex(Collection<Integer> selectedBits,
                                        int maxBit,
                                        int hexWidth,
                                        ErrorCode errorCode) {
        if (CollUtil.isEmpty(selectedBits)) {
            throw exception(errorCode);
        }

        int mask = 0;
        for (Integer bitNumber : selectedBits) {
            if (bitNumber == null || bitNumber < 1 || bitNumber > maxBit) {
                throw exception(errorCode);
            }
            mask |= (1 << (bitNumber - 1));
        }

        return String.format(Locale.ROOT, "%0" + hexWidth + "X", mask);
    }

    /**
     * 字符串转 Integer
     *
     * @param value 原始值
     * @param errorCode 错误码
     * @return Integer
     */
    private Integer parseInteger(String value, ErrorCode errorCode) {
        if (StrUtil.isBlank(value)) {
            throw exception(errorCode);
        }

        try {
            return Integer.valueOf(StrUtil.trim(value));
        } catch (NumberFormatException e) {
            log.info("[制通卡][参数错误] 数值格式错误 value={}", value);
            throw exception(errorCode);
        }
    }


    /**
     * 制作楼栋卡指令
     */
    /**
     * 制作楼栋卡指令
     *
     * 楼栋卡参数格式：
     * build = buildId,buildId
     *
     * 示例：
     * build = 23,24
     *
     * 安全要求：
     * 每一个 buildId 都必须属于当前 storeId。
     */
    private String buildBuildCardCommand(GeneralCardReqVO reqVO,
                                         StoreDO store,
                                         CardRecordDO record,
                                         Boolean deleteCard) {
        Long storeId = reqVO.getStoreId();

        if (StrUtil.isBlank(reqVO.getBuild())) {
            throw exception(CARD_RECORD_BUILD_REQUIRED);
        }

        String buildParam = StrUtil.trim(reqVO.getBuild());

        log.info("[制通卡][楼栋卡] 开始计算楼栋权限 storeId={}, build={}", storeId, buildParam);

        record.setBuildArr(buildParam);

        List<BuildDO> allBuildList = buildMapper.selectListByStoreId(storeId);
        if (CollUtil.isEmpty(allBuildList)) {
            log.info("[制通卡][楼栋卡][失败] 当前门店没有楼栋 storeId={}", storeId);
            throw exception(CARD_RECORD_BUILD_NOT_EXISTS);
        }

        // A4 楼栋卡的楼栋字段是 bit 掩码，必须使用后台维护的 bitNumber。
        // 不能把 build.code 当 bit 位；code 是业务楼栋编码/展示编码，不是协议 bit 位。
        Set<Long> selectedBuildIds = new LinkedHashSet<>();

        String[] buildArr = buildParam.split(",");
        for (String buildIdStr : buildArr) {
            if (StrUtil.isBlank(buildIdStr)) {
                throw exception(CARD_RECORD_BUILD_NOT_EXISTS);
            }

            Long buildId = parseLong(buildIdStr, CARD_RECORD_BUILD_NOT_EXISTS);

            BuildDO build = buildMapper.selectByIdAndStoreId(buildId, storeId);
            if (build == null) {
                log.info("[制通卡][楼栋卡][失败] 楼栋不存在或不属于当前门店 storeId={}, buildId={}",
                        storeId, buildId);
                throw exception(CARD_RECORD_BUILD_NOT_EXISTS);
            }

            if (StrUtil.isBlank(build.getCode())) {
                log.info("[制通卡][楼栋卡][失败] 楼栋编码为空 storeId={}, buildId={}", storeId, buildId);
                throw exception(CARD_RECORD_BUILD_CODE_EMPTY);
            }

            selectedBuildIds.add(build.getId());
        }

        String buildNum = buildBuildBitMask(storeId, allBuildList, selectedBuildIds);

        // 楼栋卡 floor_num 固定 0000
        String floorNum = "0000";

        String baseId = resolveBaseIdBuild(store, deleteCard);

        String functionMode = resolveBuildFunctionMode(reqVO.getPermission());

        String cmdStr = buildCommand(
                baseId,
                reqVO.getValidTimeStr(),
                buildNum,
                floorNum,
                functionMode,
                reqVO.getCardNumber(),
                store.getCode()
        );

        record.setBaseId(baseId);

        log.info("[制通卡][楼栋卡] 指令生成完成 storeId={}, buildNum={}, floorNum={}, functionMode={}, baseId={}",
                storeId, buildNum, floorNum, functionMode, baseId);

        return cmdStr;
    }

    /**
     * 制作全通卡指令
     *
     * 全通卡默认拥有当前门店下全部楼栋、全部楼层权限。
     */
    private String buildGeneralCardCommand(GeneralCardReqVO reqVO,
                                           StoreDO store,
                                           CardRecordDO record,
                                           Boolean deleteCard) {
        Long storeId = reqVO.getStoreId();

        log.info("[制通卡][全通卡] 开始生成全通卡指令 storeId={}", storeId);

        String buildNum = "FF";
        String floorNum = "FFFF";

        String baseId = resolveBaseIdGeneral(store, deleteCard);

        String functionMode = resolveGeneralFunctionMode(reqVO.getPermission());

        String cmdStr = buildCommand(
                baseId,
                reqVO.getValidTimeStr(),
                buildNum,
                floorNum,
                functionMode,
                reqVO.getCardNumber(),
                store.getCode()
        );

        record.setBaseId(baseId);

        log.info("[制通卡][全通卡] 指令生成完成 storeId={}, buildNum={}, floorNum={}, functionMode={}, baseId={}",
                storeId, buildNum, floorNum, functionMode, baseId);

        return cmdStr;
    }

    /**
     * 构建最终 40 位写卡指令
     *
     * 旧逻辑：
     * header = A4
     * messageId = baseId.substring(2)
     * body = messageId + timeUTC + build_num + floor_num + baseId + function_mode
     * pwd = LockUtil2.secret(header + body + macValue + hotel_uuid)
     * crc = LockUtil2.calcCrc1(header, body + pwd)
     * cmd = header + body + pwd + crc
     *
     * 注意：
     * 1. 不修改 LockUtil2 原有算法；
     * 2. LockUtil2.secret / calcCrc1 都会抛 Exception；
     * 3. 这里统一捕获后转业务异常。
     */
    private String buildCommand(String baseId,
                                String validTimeStr,
                                String buildNum,
                                String floorNum,
                                String functionMode,
                                String cardNumber,
                                String hotelCode) {
        try {
            String header = COMMAND_HEADER;

            String timeUTC = getUTCDateTime(validTimeStr);

            if (StrUtil.isBlank(baseId) || baseId.length() < 3) {
                log.info("[制通卡][指令生成失败] baseId非法 baseId={}", baseId);
                throw exception(CARD_RECORD_COMMAND_GENERATE_FAILED);
            }

            String messageId = baseId.substring(2);

            String body = messageId + timeUTC + buildNum + floorNum + baseId + functionMode;

            String secretSource = header + body + cardNumber + hotelCode;

            log.info("[制通卡][指令生成] header={}, messageId={}, timeUTC={}, buildNum={}, floorNum={}, baseId={}, functionMode={}, bodyLength={}, secretSourceLength={}",
                    header,
                    messageId,
                    timeUTC,
                    buildNum,
                    floorNum,
                    baseId,
                    functionMode,
                    body.length(),
                    secretSource.length());

            String pwd = LockUtil2.secret(secretSource);

            byte crc = LockUtil2.calcCrc1(header, body + pwd);

            String crcStr = String.format("%02X", crc & 0xFF);

            String cmd = header + body + pwd + crcStr;

            log.info("[制通卡][指令生成成功] cmdLength={}, pwd={}, crc={}",
                    cmd.length(), pwd, crcStr);

            return cmd;
        } catch (Exception e) {
            log.info("[制通卡][指令生成异常] baseId={}, validTimeStr={}, buildNum={}, floorNum={}, functionMode={}, cardNumber={}, hotelCode={}",
                    baseId,
                    validTimeStr,
                    buildNum,
                    floorNum,
                    functionMode,
                    maskCardNumber(cardNumber),
                    hotelCode,
                    e);
            throw exception(CARD_RECORD_COMMAND_GENERATE_FAILED);
        }
    }

    /**
     * 组装写卡器 JSON
     *
     * 旧逻辑：
     * cmd1 = cmdStr.substring(0, 32)
     * cmd2 = cmdStr.substring(32)
     * data[0] = cmd1
     * data[1] = cmd2 + "000000000000000000000002"
     * data[2] = "30000000000000000000000000000003"
     */
    private JSONObject buildWriteCardJson(String cmdStr, StoreDO store) {
        if (StrUtil.isBlank(cmdStr)) {
            throw exception(PRODUCTION_CARD_CMD_BUILD_ERROR);
        }

        /*
         * A4 指令固定 40 位 HEX：
         *
         * 0 - 32：header + body
         * 32 - 40：pwd + crc
         */
        if (cmdStr.length() != 40) {
            log.info("[构建写卡JSON失败][A4指令长度错误][cmd={}, length={}]", cmdStr, cmdStr.length());
            throw exception(PRODUCTION_CARD_CMD_BUILD_ERROR);
        }

        String cmd1 = cmdStr.substring(0, 32);
        String cmd2 = cmdStr.substring(32);

        List<String> cmdList = new ArrayList<>();
        cmdList.add(cmd1);
        cmdList.add(cmd2 + "000000000000000000000002");
        cmdList.add("30000000000000000000000000000003");

        JSONObject sectorJson = new JSONObject();
        sectorJson.put("sector", CardWriteConfigUtil.resolveCardSector(store));
        sectorJson.put("data", cmdList);
        sectorJson.put("sector_pwd", CardWriteConfigUtil.resolveCardSectorPwd(store));

        JSONArray jsonArray = new JSONArray();
        jsonArray.add(sectorJson);

        JSONObject jsonObject = new JSONObject();
        jsonObject.put("type", "writecard");
        jsonObject.put("data", jsonArray);

        return jsonObject;
    }


//    /**
//     * 组装写卡器 JSON
//     *
//     * 旧逻辑：
//     * cmd1 = cmdStr.substring(0, 32)
//     * cmd2 = cmdStr.substring(32)
//     * data[0] = cmd1
//     * data[1] = cmd2 + "000000000000000000000002"
//     * data[2] = "30000000000000000000000000000003"
//     */
//    private JSONObject buildWriteCardJson(String cmdStr) {
//        if (StrUtil.isBlank(cmdStr)) {
//            throw exception(PRODUCTION_CARD_CMD_BUILD_ERROR);
//        }
//
//        /*
//         * A4 指令固定 40 位 HEX：
//         *
//         * 0 - 32：header + body
//         * 32 - 40：pwd + crc
//         */
//        if (cmdStr.length() != 40) {
//            log.info("[构建写卡JSON失败][A4指令长度错误][cmd={}, length={}]", cmdStr, cmdStr.length());
//            throw exception(PRODUCTION_CARD_CMD_BUILD_ERROR);
//        }
//
//        String cmd1 = cmdStr.substring(0, 32);
//        String cmd2 = cmdStr.substring(32);
//
//        List<String> cmdList = new ArrayList<>();
//        cmdList.add(cmd1);
//        cmdList.add(cmd2 + "000000000000000000000002");
//        cmdList.add("30000000000000000000000000000003");
//
//        JSONObject sectorJson = new JSONObject();
//        sectorJson.put("sector", CardWriteConfigUtil.resolveCardSector(store));
//        sectorJson.put("data", cmdList);
//        sectorJson.put("sector_pwd", "FFFFFFFFFFFFFFFF");
//
//        JSONArray jsonArray = new JSONArray();
//        jsonArray.add(sectorJson);
//
//        JSONObject jsonObject = new JSONObject();
//        jsonObject.put("type", "writecard");
//        jsonObject.put("data", jsonArray);
//
//        return jsonObject;
//    }
    /**
     * /general 只负责生成写卡指令和新增待确认流水，绝不提前生效或改动旧卡。
     * 写卡成功/失败交由 /general/write-result 根据真实本地结果确认。
     */
    private void saveCardRecord(CardRecordDO record, String cmdStr, JSONObject writeCardJson) {
        if (record == null) {
            throw exception(CARD_RECORD_SAVE_FAILED);
        }
        Long storeId = record.getStoreId();
        String cardNumber = StrUtil.trim(record.getCardNumber());
        if (storeId == null) {
            throw exception(STORE_ID_REQUIRED);
        }
        if (StrUtil.isBlank(cardNumber)) {
            throw exception(CARD_NUMBER_REQUIRED);
        }
        LocalDateTime now = LocalDateTime.now();
        String operator = getOperatorName();
        String rawCardType = record.getCardType();
        record.setId(null);
        record.setStoreId(storeId);
        record.setCardNumber(cardNumber);
        record.setType(normalizeRecordSource(record.getType()));
        record.setRemark(null);
        record.setCardType(normalizeRecordCardType(rawCardType));
        record.setPermission(normalizeRecordPermission(record.getPermission(), rawCardType));
        record.setCmd(cmdStr);
        record.setStatus(CARD_STATUS_PENDING_WRITE);
        record.setCardContent(appendWriteResultToCardContent(
                writeCardJson == null ? null : writeCardJson.toString(),
                false, "等待本地发卡器写卡确认", null, null));
        record.setCreator(operator);
        record.setUpdater(operator);
        record.setCreateTime(now);
        record.setUpdateTime(now);
        if (cardRecordMapper.insert(record) != 1) {
            throw exception(CARD_RECORD_SAVE_FAILED);
        }
        log.info("[制通卡][待确认入库] storeId={}, recordId={}, cardNumber={}, status={}",
                storeId, record.getId(), maskCardNumber(cardNumber), record.getStatus());
    }

    /**
     * 基于 recordId+storeId+cardNumber+status(PENDING) 的条件更新：
     * - 同一条结果重复回传可幂等；不同结果不能覆盖成功/失败终态；
     * - 失败仅更新本次记录；成功才改同门店、同卡号历史生效记录为已重制；
     * - 操作和旧卡重制在一个事务中完成，不能先重制旧卡再确认新卡。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean confirmGeneralCardWriteResult(GeneralCardWriteResultReqVO reqVO) {
        if (reqVO == null || reqVO.getRecordId() == null || reqVO.getStoreId() == null
                || StrUtil.isBlank(reqVO.getCardNumber()) || reqVO.getSuccess() == null) {
            return false;
        }
        CardRecordDO record = cardRecordMapper.selectById(reqVO.getRecordId());
        String cardNumber = StrUtil.trim(reqVO.getCardNumber());
        if (record == null || !Objects.equals(record.getStoreId(), reqVO.getStoreId())
                || !cardNumber.equals(record.getCardNumber())
                || !CARD_SOURCE_WRITE_CARD.equals(record.getType())
                || !isGeneralCardRecordType(record.getCardType())) {
            log.warn("[制通卡结果回传拒绝] recordId={}, storeId={}, cardNumber={}",
                    reqVO.getRecordId(), reqVO.getStoreId(), maskCardNumber(cardNumber));
            return false;
        }
        boolean success = Boolean.TRUE.equals(reqVO.getSuccess());
        int targetStatus = success ? CARD_STATUS_EFFECTIVE : CARD_STATUS_FAILED;
        if (!Objects.equals(record.getStatus(), CARD_STATUS_PENDING_WRITE)) {
            // 幂等重试仅能确认同一结果，禁止把 FAIL/REWRITTEN 等状态改回 EFFECTIVE。
            return Objects.equals(record.getStatus(), targetStatus);
        }
        LocalDateTime now = LocalDateTime.now();
        CardRecordDO update = new CardRecordDO();
        update.setStatus(targetStatus);
        update.setUpdater(getOperatorName());
        update.setUpdateTime(now);
        update.setCardContent(appendWriteResultToCardContent(record.getCardContent(), success,
                success ? "写卡成功" : StrUtil.blankToDefault(reqVO.getFailReason(), "本地写卡失败"),
                reqVO.getLocalCode(), reqVO.getLocalRaw()));
        int changed = cardRecordMapper.update(update, new LambdaUpdateWrapper<CardRecordDO>()
                .eq(CardRecordDO::getId, record.getId())
                .eq(CardRecordDO::getStoreId, reqVO.getStoreId())
                .eq(CardRecordDO::getCardNumber, cardNumber)
                .eq(CardRecordDO::getStatus, CARD_STATUS_PENDING_WRITE)
                .eq(CardRecordDO::getDeleted, false));
        if (changed != 1) {
            // 并发回传竞争时，不得触发重制历史卡。
            CardRecordDO current = cardRecordMapper.selectById(record.getId());
            return current != null && Objects.equals(current.getStatus(), targetStatus);
        }
        if (success) {
            cardRecordMapper.rewriteEffectiveByStoreIdAndCardNumber(
                    reqVO.getStoreId(), cardNumber, CARD_STATUS_REWRITE, record.getId());
        }
        log.info("[制通卡结果已确认] storeId={}, recordId={}, status={}, success={}",
                reqVO.getStoreId(), record.getId(), targetStatus, success);
        return true;
    }

    private boolean isGeneralCardRecordType(String cardType) {
        if (StrUtil.isBlank(cardType)) {
            return false;
        }
        String value = StrUtil.trim(cardType);
        return value.contains("楼层卡") || value.contains("楼栋卡")
                || value.contains("全通卡") || value.equals("通卡") || value.equals("MASTER_CARD")
                || value.equals("FLOOR_CARD") || value.equals("BUILDING_CARD");
    }

    /**
     * 解析楼层卡权限功能码
     *
     * 旧逻辑：
     * 普通卡 = 05
     * 应急卡 = 06
     */
    private String resolveFloorFunctionMode(String permission) {
        if (permission.contains("普通卡")) {
            return "05";
        }
        if (permission.contains("应急卡")) {
            return "06";
        }
        throw exception(CARD_RECORD_PERMISSION_INVALID);
    }

    /**
     * 解析楼栋卡权限功能码
     *
     * 旧逻辑：
     * 普通卡 = 07
     * 应急卡 = 08
     */
    private String resolveBuildFunctionMode(String permission) {
        if (permission.contains("普通卡")) {
            return "07";
        }
        if (permission.contains("应急卡")) {
            return "08";
        }
        throw exception(CARD_RECORD_PERMISSION_INVALID);
    }

    /**
     * 解析全通卡权限功能码
     *
     * 旧逻辑：
     * 普通卡 = 0A
     * 应急卡 = 09
     */
    private String resolveGeneralFunctionMode(String permission) {
        if (permission.contains("普通卡")) {
            return "0A";
        }
        if (permission.contains("应急卡")) {
            return "09";
        }
        throw exception(CARD_RECORD_PERMISSION_INVALID);
    }

    /**
     * 获取楼层卡 baseId。
     * 若门店已有合法 baseIdFloor 且不是重置制卡，则复用；否则后端统一生成并回写。
     */
    private String resolveBaseIdFloor(StoreDO store, Boolean deleteCard) {
        String oldBaseId = normalizeBaseIdForUse(store.getBaseIdFloor());
        if (StrUtil.isBlank(oldBaseId) || Boolean.TRUE.equals(deleteCard)) {
            String baseId = CardWriteConfigUtil.generateBaseId();
            int rows = storeMapper.updateBaseIdFloor(store.getId(), baseId);
            if (rows <= 0) {
                throw exception(CARD_RECORD_BASE_ID_UPDATE_FAILED);
            }
            return baseId;
        }
        return oldBaseId;
    }

    /**
     * 获取楼栋卡 baseId。
     */
    private String resolveBaseIdBuild(StoreDO store, Boolean deleteCard) {
        String oldBaseId = normalizeBaseIdForUse(store.getBaseIdBuild());
        if (StrUtil.isBlank(oldBaseId) || Boolean.TRUE.equals(deleteCard)) {
            String baseId = CardWriteConfigUtil.generateBaseId();
            int rows = storeMapper.updateBaseIdBuild(store.getId(), baseId);
            if (rows <= 0) {
                throw exception(CARD_RECORD_BASE_ID_UPDATE_FAILED);
            }
            return baseId;
        }
        return oldBaseId;
    }

    /**
     * 获取全通卡 baseId。
     */
    private String resolveBaseIdGeneral(StoreDO store, Boolean deleteCard) {
        String oldBaseId = normalizeBaseIdForUse(store.getBaseIdGeneral());
        if (StrUtil.isBlank(oldBaseId) || Boolean.TRUE.equals(deleteCard)) {
            String baseId = CardWriteConfigUtil.generateBaseId();
            int rows = storeMapper.updateBaseIdGeneral(store.getId(), baseId);
            if (rows <= 0) {
                throw exception(CARD_RECORD_BASE_ID_UPDATE_FAILED);
            }
            return baseId;
        }
        return oldBaseId;
    }

    /**
     * 历史数据可能为空、带 0x 或格式非法；非法时按未配置处理，避免继续写出错误卡。
     */
    private String normalizeBaseIdForUse(String value) {
        try {
            return CardWriteConfigUtil.normalizeBaseId(value);
        } catch (ServiceException | IllegalArgumentException ex) {
            return null;
        }
    }

    /**
     * 获取门店写卡配置。PC 端删卡/制卡都不能再使用前端硬编码扇区和密码，统一从 h_store 读取。
     */
    private StoreDO getStoreForWriteCardConfig(Long storeId) {
        if (storeId == null) {
            throw exception(STORE_ID_REQUIRED);
        }
        StoreDO store = storeMapper.selectByIdAndDeletedFalse(storeId);
        if (store == null) {
            throw exception(PRODUCTION_CARD_STORE_NOT_EXISTS);
        }
        return store;
    }

    /**
     * 参数校验
     */
    private void validateGeneralCardReq(GeneralCardReqVO reqVO) {
        if (reqVO == null) {
            throw exception(CARD_RECORD_PARAM_REQUIRED);
        }
        if (reqVO.getStoreId() == null) {
            throw exception(CARD_RECORD_HOTEL_ID_REQUIRED);
        }
        if (StrUtil.isBlank(reqVO.getCardType())) {
            throw exception(CARD_RECORD_CARD_TYPE_REQUIRED);
        }
        if (StrUtil.isBlank(reqVO.getCardNumber())) {
            throw exception(CARD_RECORD_CARD_NUMBER_REQUIRED);
        }
        if (StrUtil.isBlank(reqVO.getValidTimeStr())) {
            throw exception(CARD_RECORD_VALID_TIME_REQUIRED);
        }
        if (StrUtil.isBlank(reqVO.getPermission())) {
            throw exception(CARD_RECORD_PERMISSION_REQUIRED);
        }
    }

    /**
     * 解析有效时间
     *
     * 支持格式：
     * 1. yyyy-MM-dd HH:mm:ss
     * 2. yyyy-MM-dd
     * 3. yyyy-MM-dd HH:mm:ss.SSS
     * 4. yyyy-MM-ddTHH:mm:ss
     *
     * @param validTimeStr 前端传入的有效时间字符串
     * @return LocalDateTime 有效时间
     */
    private LocalDateTime parseValidTime(String validTimeStr) {
        if (StrUtil.isBlank(validTimeStr)) {
            throw exception(CARD_RECORD_VALID_TIME_REQUIRED);
        }

        String value = validTimeStr.trim();

        try {
            // 1. 只传日期：yyyy-MM-dd
            // 例如：2026-03-28
            // 默认设置为当天 23:59:59
            if (value.matches("\\d{4}-\\d{2}-\\d{2}$")) {
                LocalDate localDate = LocalDate.parse(value, DateTimeFormatter.ofPattern("yyyy-MM-dd"));
                return LocalDateTime.of(localDate, LocalTime.of(23, 59, 59));
            }

            // 2. 标准日期时间：yyyy-MM-dd HH:mm:ss
            // 例如：2026-03-28 00:00:00
            if (value.matches("\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}$")) {
                return LocalDateTime.parse(value, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
            }

            // 3. 带毫秒：yyyy-MM-dd HH:mm:ss.SSS
            // 例如：2026-03-28 00:00:00.000
            if (value.matches("\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}\\.\\d{3}$")) {
                return LocalDateTime.parse(value, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS"));
            }

            // 4. ISO 格式：yyyy-MM-ddTHH:mm:ss
            // 例如：2026-03-28T00:00:00
            if (value.matches("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}$")) {
                return LocalDateTime.parse(value);
            }

            log.info("[制通卡][时间格式错误] validTimeStr={}", validTimeStr);
            throw exception(CARD_RECORD_VALID_TIME_FORMAT_ERROR);
        } catch (Exception e) {
            log.info("[制通卡][时间解析失败] validTimeStr={}", validTimeStr, e);
            throw exception(CARD_RECORD_VALID_TIME_FORMAT_ERROR);
        }
    }



    /**
     * 当前时间格式化
     */
    private String formatNow() {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date());
    }

    /**
     * 转 UTC 时间戳 HEX
     *
     * 说明：
     * 1. 输入 dateTime 按北京时间理解；
     * 2. 转成 Unix 秒级时间戳；
     * 3. 输出 4 字节 8 位大写 HEX；
     *
     * 示例：
     * 2026-05-11 22:52:23 -> 6A01ED27
     */
    private String getUTCDateTime(String dateTime) {
        if (StrUtil.isBlank(dateTime)) {
            log.warn("[制卡][UTC时间转换失败][原因=时间为空]");
            throw exception(CARD_RECORD_VALID_TIME_FORMAT_ERROR);
        }

        try {
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

            LocalDateTime localDateTime = LocalDateTime.parse(dateTime, formatter);

            /*
             * 重点：
             * 这里明确告诉程序：传进来的 dateTime 是北京时间。
             * 不依赖服务器默认时区。
             */
            long seconds = localDateTime
                    .atZone(ZoneId.of("Asia/Shanghai"))
                    .toEpochSecond();

            return String.format("%08X", seconds);
        } catch (Exception e) {
            log.warn("[制卡][UTC时间转换失败][dateTime={}]", dateTime, e);
            throw exception(CARD_RECORD_VALID_TIME_FORMAT_ERROR);
        }
    }

    /**
     * 去重并排序
     */
    private List<Integer> distinctAndSort(List<Integer> list) {
        if (CollUtil.isEmpty(list)) {
            return new ArrayList<>();
        }
        List<Integer> result = new ArrayList<>(new LinkedHashSet<>(list));
        Collections.sort(result);
        return result;
    }

    /**
     * String 转 Long
     */
    private Long parseLong(String value, ErrorCode errorCode) {
        try {
            return Long.parseLong(value);
        } catch (Exception e) {
            throw exception(errorCode);
        }
    }

    /**
     * 日志脱敏卡号
     */
    private String maskCardNumber(String cardNumber) {
        if (StrUtil.isBlank(cardNumber)) {
            return "";
        }
        if (cardNumber.length() <= 4) {
            return "****";
        }
        return StrUtil.subPre(cardNumber, 2) + "****" + StrUtil.subSuf(cardNumber, cardNumber.length() - 2);
    }

}
