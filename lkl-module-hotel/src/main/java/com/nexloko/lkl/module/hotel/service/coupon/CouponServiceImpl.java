package com.nexloko.lkl.module.hotel.service.coupon;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.nexloko.lkl.module.hotel.controller.admin.coupon.vo.CouponPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.coupon.vo.CouponSaveReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.coupon.vo.CouponVerifyReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.coupon.vo.CouponVerifyRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.coupon.CouponDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.couponrecord.CouponRecordDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.coupontype.CouponTypeDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.guests.GuestsDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.liveorder.LiveOrderDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.mysql.coupon.CouponMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.couponrecord.CouponRecordMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.coupontype.CouponTypeMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.guests.GuestsMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.liveorder.LiveOrderMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.framework.common.util.collection.CollectionUtils.convertList;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.*;

/**
 * 权益券 Service 实现类
 *
 * @author jack
 */
@Service
@Validated
public class CouponServiceImpl implements CouponService {

    /** 已使用 */
    private static final int STATUS_USED = 0;
    /** 未使用 */
    private static final int STATUS_UNUSED = 1;
    /** 已过期 */
    private static final int STATUS_EXPIRED = 2;

    private static final int SOURCE_PC = 1;

    @Resource
    private CouponMapper couponMapper;
    @Resource
    private CouponTypeMapper couponTypeMapper;
    @Resource
    private CouponRecordMapper couponRecordMapper;
    @Resource
    private StoreMapper storeMapper;
    @Resource
    private LiveOrderMapper liveOrderMapper;
    @Resource
    private GuestsMapper guestsMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createCoupon(CouponSaveReqVO createReqVO) {
        normalizeReqVO(createReqVO);
        resolveBeginEndTime(createReqVO);
        validateCouponForCreateOrUpdate(createReqVO, true);

        CouponDO coupon = BeanUtils.toBean(createReqVO, CouponDO.class);
        coupon.setStatus(createReqVO.getStatus() == null ? STATUS_UNUSED : createReqVO.getStatus());
        coupon.setCouponCount(createReqVO.getCouponCount() == null ? 0 : createReqVO.getCouponCount());
        coupon.setCode(StrUtil.blankToDefault(createReqVO.getCode(), generateCouponCode(createReqVO.getStoreId())));
        fillTypeName(coupon);
        refreshStatusByCountAndTime(coupon, LocalDateTime.now());

        if (couponMapper.selectByStoreIdAndCode(coupon.getStoreId(), coupon.getCode()) != null) {
            throw exception(COUPON_CODE_DUPLICATE);
        }

        couponMapper.insert(coupon);
        return coupon.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateCoupon(CouponSaveReqVO updateReqVO) {
        if (updateReqVO.getId() == null) {
            throw exception(COUPON_ID_IS_NULL);
        }
        CouponDO dbCoupon = validateCouponExists(updateReqVO.getId());
        normalizeReqVO(updateReqVO);
        resolveBeginEndTime(updateReqVO);
        if (updateReqVO.getCouponCount() == null) {
            updateReqVO.setCouponCount(dbCoupon.getCouponCount());
        }
        validateCouponForCreateOrUpdate(updateReqVO, false);

        CouponDO updateObj = BeanUtils.toBean(updateReqVO, CouponDO.class);
        updateObj.setCouponCount(updateReqVO.getCouponCount());
        updateObj.setCode(StrUtil.blankToDefault(updateReqVO.getCode(), dbCoupon.getCode()));
        fillTypeName(updateObj);
        refreshStatusByCountAndTime(updateObj, LocalDateTime.now());

        CouponDO sameCode = couponMapper.selectByStoreIdAndCode(updateObj.getStoreId(), updateObj.getCode());
        if (sameCode != null && !sameCode.getId().equals(updateReqVO.getId())) {
            throw exception(COUPON_CODE_DUPLICATE);
        }
        couponMapper.updateById(updateObj);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteCoupon(Long id) {
        if (id == null) {
            throw exception(COUPON_ID_IS_NULL);
        }
        validateCouponExists(id);
        couponMapper.deleteById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteCouponListByIds(List<Long> ids) {
        if (CollUtil.isEmpty(ids)) {
            throw exception(COUPON_IDS_IS_EMPTY);
        }
        validateCouponListExists(ids);
        couponMapper.deleteByIds(ids);
    }

    @Override
    public CouponDO getCoupon(Long id) {
        if (id == null) {
            throw exception(COUPON_ID_IS_NULL);
        }
        CouponDO coupon = couponMapper.selectById(id);
        fillCalculatedFields(coupon);
        return coupon;
    }

    @Override
    public PageResult<CouponDO> getCouponPage(CouponPageReqVO pageReqVO) {
        fillOrderIdByOrderCode(pageReqVO);
        PageResult<CouponDO> pageResult = couponMapper.selectPage(pageReqVO);
        if (pageResult != null && pageResult.getList() != null) {
            pageResult.getList().forEach(this::fillCalculatedFields);
        }
        return pageResult;
    }

    @Override
    public List<CouponDO> getCouponList(CouponPageReqVO pageReqVO) {
        fillOrderIdByOrderCode(pageReqVO);
        List<CouponDO> list = couponMapper.selectList(pageReqVO);
        list.forEach(this::fillCalculatedFields);
        return list;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CouponVerifyRespVO verifyCoupon(CouponVerifyReqVO reqVO) {
        if (reqVO == null) {
            throw exception(COUPON_VERIFY_PARAM_REQUIRED);
        }
        String code = StrUtil.trim(reqVO.getCode());
        Integer verifyCount = reqVO.getVerifyCount() == null ? 1 : reqVO.getVerifyCount();
        Integer verifySource = reqVO.getVerifySource() == null ? SOURCE_PC : reqVO.getVerifySource();
        LocalDateTime now = LocalDateTime.now();

        if (StrUtil.isBlank(code)) {
            throw exception(COUPON_CODE_REQUIRED);
        }
        if (reqVO.getStoreId() == null) {
            throw exception(STORE_ID_REQUIRED);
        }
        if (verifyCount <= 0) {
            throw exception(COUPON_VERIFY_COUNT_ILLEGAL);
        }

        CouponDO coupon = couponMapper.selectByStoreIdAndCodeForVerify(reqVO.getStoreId(), code);
        if (coupon == null) {
            throw exception(COUPON_NOT_EXISTS);
        }
        // 补齐订单编号、住客、门店等展示字段，保证核销记录与核销返回值不再只显示内部 orderId。
        fillCalculatedFields(coupon);

        refreshStatusByCountAndTime(coupon, now);
        if (coupon.getBeginTime() != null && coupon.getBeginTime().isAfter(now)) {
            throw exception(COUPON_NOT_EFFECTIVE);
        }
        if (coupon.getStatus() != null && coupon.getStatus() == STATUS_USED) {
            throw exception(COUPON_ALREADY_USED);
        }
        if (coupon.getStatus() != null && coupon.getStatus() == STATUS_EXPIRED) {
            throw exception(COUPON_EXPIRED);
        }

        // 校验核销时段（券类型配置的 verifyStartTime ~ verifyEndTime）
        validateVerifyTimeRange(coupon, now);

        int total = defaultInt(coupon.getNumber(), 1);
        int beforeCount = defaultInt(coupon.getCouponCount(), 0);
        int remainingCount = total - beforeCount;
        if (remainingCount <= 0) {
            throw exception(COUPON_ALREADY_USED);
        }
        if (verifyCount > remainingCount) {
            throw exception(COUPON_VERIFY_COUNT_OVER_LIMIT);
        }

        String verifyUser = StrUtil.blankToDefault(StrUtil.trim(reqVO.getVerifyUser()), getCurrentUsername());
        int afterCount = beforeCount + verifyCount;
        int newStatus = afterCount >= total ? STATUS_USED : STATUS_UNUSED;

        int updateRows = couponMapper.updateVerifySummaryByCount(
                coupon.getId(), coupon.getStoreId(), beforeCount, newStatus, afterCount,
                verifyUser, now, verifySource, getCurrentUsername());
        if (updateRows <= 0) {
            // 一般是并发核销导致 couponCount 已被其他请求改动。前端重新扫码/刷新后再核销即可。
            throw exception(COUPON_VERIFY_FAILED);
        }

        CouponRecordDO record = CouponRecordDO.builder()
                .couponId(coupon.getId())
                .typeId(coupon.getTypeId())
                .type(coupon.getType())
                .code(coupon.getCode())
                .orderId(coupon.getOrderId())
                .orderCode(coupon.getOrderCode())
                .storeId(coupon.getStoreId())
                .verifyCount(verifyCount)
                .beforeCount(beforeCount)
                .afterCount(afterCount)
                .verifyUser(verifyUser)
                .verifyTime(now)
                .verifySource(verifySource)
                .remark(StrUtil.trim(reqVO.getRemark()))
                .build();
        couponRecordMapper.insert(record);

        return CouponVerifyRespVO.builder()
                .couponId(coupon.getId())
                .recordId(record.getId())
                .code(coupon.getCode())
                .type(coupon.getType())
                .orderId(coupon.getOrderId())
                .orderCode(coupon.getOrderCode())
                .storeId(coupon.getStoreId())
                .number(total)
                .verifyCount(verifyCount)
                .couponCount(afterCount)
                .remainingCount(Math.max(total - afterCount, 0))
                .status(newStatus)
                .verifyUser(verifyUser)
                .verifyTime(now)
                .build();
    }

    private void fillOrderIdByOrderCode(CouponPageReqVO reqVO) {
        if (reqVO == null || StrUtil.isBlank(reqVO.getOrderCode()) || reqVO.getOrderId() != null) {
            return;
        }
        LiveOrderDO liveOrder = liveOrderMapper.selectOne(new LambdaQueryWrapper<LiveOrderDO>()
                .select(LiveOrderDO::getId, LiveOrderDO::getCode, LiveOrderDO::getStoreId)
                .eq(StrUtil.isNotBlank(reqVO.getOrderCode()), LiveOrderDO::getCode, StrUtil.trim(reqVO.getOrderCode()))
                .eq(reqVO.getStoreId() != null, LiveOrderDO::getStoreId, reqVO.getStoreId())
                .eq(LiveOrderDO::getDeleted, false)
                .last("LIMIT 1"));
        // 查不到时设置一个不存在的 ID，避免忽略订单编号条件返回当前门店全部券。
        reqVO.setOrderId(liveOrder == null ? -1L : liveOrder.getId());
    }

    private CouponDO validateCouponExists(Long id) {
        CouponDO coupon = couponMapper.selectById(id);
        if (coupon == null) {
            throw exception(COUPON_NOT_EXISTS);
        }
        return coupon;
    }

    private void validateCouponListExists(List<Long> ids) {
        List<CouponDO> couponList = couponMapper.selectBatchIds(ids);
        List<Long> dbIds = convertList(couponList, CouponDO::getId);
        Set<Long> dbIdSet = new HashSet<>(dbIds);
        List<Long> diffIds = ids.stream().filter(id -> !dbIdSet.contains(id)).collect(Collectors.toList());
        if (CollUtil.isNotEmpty(diffIds)) {
            throw exception(COUPON_NOT_EXISTS);
        }
    }

    private void normalizeReqVO(CouponSaveReqVO reqVO) {
        if (reqVO == null) {
            return;
        }
        reqVO.setType(StrUtil.trim(reqVO.getType()));
        reqVO.setCode(StrUtil.trim(reqVO.getCode()));
        reqVO.setOrderCode(StrUtil.trim(reqVO.getOrderCode()));
        reqVO.setPhone(StrUtil.trim(reqVO.getPhone()));
        reqVO.setVerifyUser(StrUtil.trim(reqVO.getVerifyUser()));
        reqVO.setRemark(StrUtil.trim(reqVO.getRemark()));
        reqVO.setBeginDate(StrUtil.trim(reqVO.getBeginDate()));
        reqVO.setEndDate(StrUtil.trim(reqVO.getEndDate()));
    }

    /**
     * 根据券自身的核销时段，自动填充 beginTime / endTime：
     * - 前端只传 beginDate / endDate（yyyy-MM-dd）
     * - 后端从券自身的 verifyStartTime / verifyEndTime 获取时间
     * - 拼接成 yyyy-MM-dd HH:mm:ss 格式的 LocalDateTime
     */
    private void resolveBeginEndTime(CouponSaveReqVO reqVO) {
        if (reqVO == null || reqVO.getTypeId() == null) {
            return;
        }

        String startTime = reqVO.getVerifyStartTime();
        String endTime = reqVO.getVerifyEndTime();

        if (StrUtil.isBlank(startTime) || StrUtil.isBlank(endTime)) {
            return;
        }

        if (StrUtil.isNotBlank(reqVO.getBeginDate())) {
            reqVO.setBeginTime(LocalDateTime.parse(reqVO.getBeginDate() + " " + startTime,
                    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")));
        }
        if (StrUtil.isNotBlank(reqVO.getEndDate())) {
            reqVO.setEndTime(LocalDateTime.parse(reqVO.getEndDate() + " " + endTime,
                    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")));
        }
    }

    private void validateCouponForCreateOrUpdate(CouponSaveReqVO reqVO, boolean create) {
        if (reqVO == null) {
            throw exception(COUPON_NOT_EXISTS);
        }
        if (reqVO.getStoreId() == null) {
            throw exception(STORE_ID_REQUIRED);
        }
        if (reqVO.getTypeId() == null) {
            throw exception(COUPON_TYPE_IS_EMPTY);
        }
        CouponTypeDO couponType = couponTypeMapper.selectById(reqVO.getTypeId());
        if (couponType == null || (couponType.getDeleted() != null && couponType.getDeleted())) {
            throw exception(COUPON_TYPE_NOT_EXISTS);
        }
        if (couponType.getStatus() != null && couponType.getStatus() == 0) {
            throw exception(COUPON_TYPE_DISABLED);
        }
        if (!couponType.getStoreId().equals(reqVO.getStoreId())) {
            throw exception(COUPON_TYPE_STORE_NOT_MATCH);
        }
        if (reqVO.getBeginTime() == null) {
            throw exception(COUPON_BEGIN_TIME_IS_NULL);
        }
        if (reqVO.getEndTime() == null) {
            throw exception(COUPON_END_TIME_IS_NULL);
        }
        if (!reqVO.getBeginTime().isBefore(reqVO.getEndTime())) {
            throw exception(COUPON_TIME_ILLEGAL);
        }
        StoreDO store = storeMapper.selectByIdAndDeletedFalse(reqVO.getStoreId());
        if (store == null) {
            throw exception(STORE_NOT_EXISTS);
        }
        LiveOrderDO liveOrder = resolveLiveOrderForCoupon(reqVO);
        reqVO.setOrderId(liveOrder.getId());
        fillCouponPhone(reqVO, liveOrder);
        if (reqVO.getNumber() == null || reqVO.getNumber() <= 0) {
            throw exception(COUPON_NUMBER_ILLEGAL);
        }
        if (reqVO.getCouponCount() != null && reqVO.getCouponCount() < 0) {
            throw exception(COUPON_COUNT_ILLEGAL);
        }
        if (reqVO.getCouponCount() != null && reqVO.getNumber() != null && reqVO.getCouponCount() > reqVO.getNumber()) {
            throw exception(COUPON_COUNT_OVER_NUMBER);
        }
        if (create && StrUtil.isNotBlank(reqVO.getCode())
                && couponMapper.selectByStoreIdAndCode(reqVO.getStoreId(), reqVO.getCode()) != null) {
            throw exception(COUPON_CODE_DUPLICATE);
        }
    }

    /**
     * 后台页面已经把“订单ID”改为“订单编号”，这里兼容两种入参：
     * 1. orderId：旧页面/订单详情页仍可传内部主键；
     * 2. orderCode：新页面按订单编号发券。
     */
    private LiveOrderDO resolveLiveOrderForCoupon(CouponSaveReqVO reqVO) {
        if (reqVO.getOrderId() != null) {
            LiveOrderDO liveOrder = liveOrderMapper.selectById(reqVO.getOrderId());
            if (liveOrder == null || !reqVO.getStoreId().equals(liveOrder.getStoreId())
                    || (liveOrder.getDeleted() != null && liveOrder.getDeleted())) {
                throw exception(LIVE_ORDER_STORE_NOT_MATCH);
            }
            return liveOrder;
        }

        if (StrUtil.isBlank(reqVO.getOrderCode())) {
            throw exception(LIVE_ORDER_ID_REQUIRED);
        }

        LiveOrderDO liveOrder = liveOrderMapper.selectOne(new LambdaQueryWrapper<LiveOrderDO>()
                .select(LiveOrderDO::getId, LiveOrderDO::getCode, LiveOrderDO::getStoreId)
                .eq(LiveOrderDO::getCode, StrUtil.trim(reqVO.getOrderCode()))
                .eq(LiveOrderDO::getStoreId, reqVO.getStoreId())
                .eq(LiveOrderDO::getDeleted, false)
                .last("LIMIT 1"));
        if (liveOrder == null) {
            throw exception(LIVE_ORDER_STORE_NOT_MATCH);
        }
        return liveOrder;
    }

    private void fillTypeName(CouponDO coupon) {
        if (coupon == null || coupon.getTypeId() == null) {
            return;
        }
        CouponTypeDO couponType = couponTypeMapper.selectById(coupon.getTypeId());
        if (couponType != null) {
            coupon.setType(couponType.getName());
        }
    }

    private void fillCalculatedFields(CouponDO coupon) {
        if (coupon == null) {
            return;
        }
        coupon.setRemainingCount(
                Math.max(defaultInt(coupon.getNumber(), 0) - defaultInt(coupon.getCouponCount(), 0), 0));
        if (StrUtil.isBlank(coupon.getStoreName()) && coupon.getStoreId() != null) {
            StoreDO store = storeMapper.selectById(coupon.getStoreId());
            if (store != null) {
                coupon.setStoreName(store.getName());
            }
        }
        if (coupon.getOrderId() != null && coupon.getStoreId() != null) {
            LiveOrderDO liveOrder = liveOrderMapper.selectOne(new LambdaQueryWrapper<LiveOrderDO>()
                    .select(LiveOrderDO::getId, LiveOrderDO::getCode, LiveOrderDO::getStoreId, LiveOrderDO::getRoomId)
                    .eq(LiveOrderDO::getId, coupon.getOrderId())
                    .eq(LiveOrderDO::getStoreId, coupon.getStoreId())
                    .eq(LiveOrderDO::getDeleted, false)
                    .last("LIMIT 1"));
            if (liveOrder != null) {
                coupon.setOrderCode(liveOrder.getCode());
            }

            List<GuestsDO> guests = guestsMapper.selectListByOrderIdAndStoreId(coupon.getOrderId(),
                    coupon.getStoreId());
            if (CollUtil.isNotEmpty(guests)) {
                GuestsDO displayGuest = selectDisplayGuestForCoupon(guests, coupon.getPhone());
                if (displayGuest != null) {
                    coupon.setGuestName(displayGuest.getName());
                    coupon.setGuestPhone(displayGuest.getPhone());
                    if (StrUtil.isBlank(coupon.getPhone())) {
                        coupon.setPhone(displayGuest.getPhone());
                    }
                } else if (StrUtil.isNotBlank(coupon.getPhone())) {
                    coupon.setGuestPhone(coupon.getPhone());
                }
            } else if (StrUtil.isNotBlank(coupon.getPhone())) {
                coupon.setGuestPhone(coupon.getPhone());
            }
        }
    }

    private void fillCouponPhone(CouponSaveReqVO reqVO, LiveOrderDO liveOrder) {
        String phone = StrUtil.trim(reqVO.getPhone());
        if (StrUtil.isBlank(phone) && liveOrder != null && liveOrder.getId() != null) {
            GuestsDO guest = selectPreferredGuestForCoupon(liveOrder.getId(), reqVO.getStoreId(), null);
            if (guest != null) {
                phone = StrUtil.trim(guest.getPhone());
            }
        }
        if (StrUtil.isBlank(phone)) {
            throw exception(COUPON_PHONE_REQUIRED);
        }
        reqVO.setPhone(phone);
    }

    private GuestsDO selectPreferredGuestForCoupon(Long orderId, Long storeId, String phone) {
        List<GuestsDO> guests = guestsMapper.selectListByOrderIdAndStoreId(orderId, storeId);
        return selectDisplayGuestForCoupon(guests, phone);
    }

    private GuestsDO selectDisplayGuestForCoupon(List<GuestsDO> guests, String phone) {
        if (CollUtil.isEmpty(guests)) {
            return null;
        }
        String cleanPhone = StrUtil.trim(phone);
        if (StrUtil.isNotBlank(cleanPhone)) {
            GuestsDO matched = guests.stream()
                    .filter(item -> cleanPhone.equals(StrUtil.trim(item.getPhone())))
                    .findFirst()
                    .orElse(null);
            if (matched != null) {
                return matched;
            }
        }
        return guests.stream()
                .filter(item -> item.getIsMain() != null && item.getIsMain() == 1)
                .findFirst()
                .orElse(guests.get(0));
    }

    private void refreshStatusByCountAndTime(CouponDO coupon, LocalDateTime now) {
        if (coupon == null) {
            return;
        }
        int number = defaultInt(coupon.getNumber(), 1);
        int used = defaultInt(coupon.getCouponCount(), 0);
        if (coupon.getEndTime() != null && coupon.getEndTime().isBefore(now) && used < number) {
            coupon.setStatus(STATUS_EXPIRED);
            return;
        }
        coupon.setStatus(used >= number ? STATUS_USED : STATUS_UNUSED);
    }

    /**
     * 校验当前时间是否在券配置的核销时段内。
     * 使用券自身的 verifyStartTime / verifyEndTime 进行校验。
     * 例如：核销时段为 06:30 ~ 10:30（早餐），
     * 如果当前时间是 11:00，则不允许核销。
     */
    private void validateVerifyTimeRange(CouponDO coupon, LocalDateTime now) {
        if (coupon == null) {
            return;
        }

        String startTime = coupon.getVerifyStartTime();
        String endTime = coupon.getVerifyEndTime();

        // 如果券没有配置核销时段，则不校验
        if (StrUtil.isBlank(startTime) || StrUtil.isBlank(endTime)) {
            return;
        }

        LocalTime currentTime = now.toLocalTime();
        LocalTime verifyStart = LocalTime.parse(startTime, DateTimeFormatter.ofPattern("HH:mm"));
        LocalTime verifyEnd = LocalTime.parse(endTime, DateTimeFormatter.ofPattern("HH:mm"));

        // 闭区间判断：等于边界点时允许核销
        if (currentTime.isBefore(verifyStart) || currentTime.isAfter(verifyEnd)) {
            throw exception(COUPON_VERIFY_TIME_NOT_MATCH);
        }
    }

    private int defaultInt(Integer value, int defaultValue) {
        return value == null ? defaultValue : value;
    }

    private String generateCouponCode(Long storeId) {
        String date = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase();
        return "CP" + storeId + date + suffix;
    }

    private String getCurrentUsername() {
        String username = SecurityFrameworkUtils.getLoginUsername();
        return StrUtil.blankToDefault(username, "system");
    }
}