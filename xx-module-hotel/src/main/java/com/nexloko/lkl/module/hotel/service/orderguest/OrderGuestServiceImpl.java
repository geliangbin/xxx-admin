package com.nexloko.lkl.module.hotel.service.orderguest;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.module.hotel.controller.admin.orderguest.vo.OrderGuestPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.orderguest.vo.OrderGuestSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.orderguest.OrderGuestDO;
import com.nexloko.lkl.module.hotel.dal.mysql.orderguest.OrderGuestMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.*;

/**
 * 入住单-客人关联 Service 实现类
 *
 * @author 耐克斯
 */
@Service
@Validated
public class OrderGuestServiceImpl implements OrderGuestService {

    @Resource
    private OrderGuestMapper orderGuestMapper;

    /**
     * 新增入住单-客人关联
     *
     * @param createReqVO 新增请求参数
     * @return 主键ID
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createOrderGuest(OrderGuestSaveReqVO createReqVO) {
        // 1. 基础参数校验
        validateCreateParam(createReqVO);

        // 2. 转换对象
        OrderGuestDO orderGuest = BeanUtils.toBean(createReqVO, OrderGuestDO.class);

        // 3. 插入
        orderGuestMapper.insert(orderGuest);

        // 4. 返回主键
        return orderGuest.getId();
    }

    /**
     * 修改入住单-客人关联
     *
     * @param updateReqVO 修改请求参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateOrderGuest(OrderGuestSaveReqVO updateReqVO) {
        // 1. 基础参数校验
        validateUpdateParam(updateReqVO);

        // 2. 校验记录存在
        validateOrderGuestExists(updateReqVO.getId());

        // 3. 转换并更新
        OrderGuestDO updateObj = BeanUtils.toBean(updateReqVO, OrderGuestDO.class);
        orderGuestMapper.updateById(updateObj);
    }

    /**
     * 删除单条入住单-客人关联
     *
     * @param id 主键ID
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteOrderGuest(Long id) {
        // 1. 校验ID
        validateId(id);

        // 2. 校验记录存在
        validateOrderGuestExists(id);

        // 3. 删除
        orderGuestMapper.deleteById(id);
    }

    /**
     * 批量删除入住单-客人关联
     *
     * @param ids 主键ID列表
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteOrderGuestListByIds(List<Long> ids) {
        // 1. 校验ID列表
        List<Long> validIds = validateIds(ids);

        // 2. 逐个校验存在性
        for (Long id : validIds) {
            validateOrderGuestExists(id);
        }

        // 3. 批量删除
        orderGuestMapper.deleteByIds(validIds);
    }

    /**
     * 查询详情
     *
     * @param id 主键ID
     * @return 入住单-客人关联记录
     */
    @Override
    public OrderGuestDO getOrderGuest(Long id) {
        validateId(id);
        return orderGuestMapper.selectById(id);
    }

    /**
     * 分页查询
     *
     * @param pageReqVO 分页参数
     * @return 分页结果
     */
    @Override
    public PageResult<OrderGuestDO> getOrderGuestPage(OrderGuestPageReqVO pageReqVO) {
        if (pageReqVO == null) {
            throw exception(ORDER_GUEST_PARAM_REQUIRED);
        }
        return orderGuestMapper.selectPage(pageReqVO);
    }

    /**
     * 校验记录是否存在
     *
     * @param id 主键ID
     */
    private void validateOrderGuestExists(Long id) {
        if (orderGuestMapper.selectById(id) == null) {
            throw exception(ORDER_GUEST_NOT_EXISTS);
        }
    }

    /**
     * 校验新增参数
     *
     * @param reqVO 请求参数
     */
    private void validateCreateParam(OrderGuestSaveReqVO reqVO) {
        if (reqVO == null) {
            throw exception(ORDER_GUEST_PARAM_REQUIRED);
        }

        // 这里可以继续补充业务字段校验，例如：
        // if (reqVO.getOrderId() == null) {
        //     throw exception(ORDER_GUEST_ORDER_ID_REQUIRED);
        // }
        // if (reqVO.getGuestId() == null) {
        //     throw exception(ORDER_GUEST_GUEST_ID_REQUIRED);
        // }
    }

    /**
     * 校验修改参数
     *
     * @param reqVO 请求参数
     */
    private void validateUpdateParam(OrderGuestSaveReqVO reqVO) {
        if (reqVO == null) {
            throw exception(ORDER_GUEST_PARAM_REQUIRED);
        }
        if (reqVO.getId() == null) {
            throw exception(ORDER_GUEST_ID_REQUIRED);
        }

        // 这里也可以继续补业务字段校验
        // if (reqVO.getOrderId() == null) {
        //     throw exception(ORDER_GUEST_ORDER_ID_REQUIRED);
        // }
        // if (reqVO.getGuestId() == null) {
        //     throw exception(ORDER_GUEST_GUEST_ID_REQUIRED);
        // }
    }

    /**
     * 校验单个ID
     *
     * @param id 主键ID
     */
    private void validateId(Long id) {
        if (id == null) {
            throw exception(ORDER_GUEST_ID_REQUIRED);
        }
    }

    /**
     * 校验ID列表
     *
     * @param ids ID列表
     * @return 过滤后的有效ID列表
     */
    private List<Long> validateIds(List<Long> ids) {
        if (CollectionUtils.isEmpty(ids)) {
            throw exception(ORDER_GUEST_IDS_REQUIRED);
        }

        List<Long> validIds = ids.stream()
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());

        if (CollectionUtils.isEmpty(validIds)) {
            throw exception(ORDER_GUEST_IDS_REQUIRED);
        }

        return validIds;
    }
}