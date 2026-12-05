package com.nexloko.lkl.module.hotel.service.iot.manage;

import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.*;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.IotThingModelPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.IotThingModelRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.IotThingModelSaveReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.IotThingModelTslRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotProductDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotThingModelDO;
import com.nexloko.lkl.module.hotel.dal.mysql.iot.IotProductMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.iot.IotThingModelMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.IotMqttErrorCodeConstants.IOT_MANAGE_PRODUCT_NOT_FOUND;
import static com.nexloko.lkl.module.hotel.enums.IotMqttErrorCodeConstants.IOT_MANAGE_THING_MODEL_DUPLICATE;

/**
 * IoT 物模型管理 Service
 *
 * 负责物模型属性、服务、事件的查询、新增、修改、删除
 * 以及 TSL 数据组装。
 */
@Service
public class IotThingModelManagementService {

    @Resource
    private IotThingModelMapper mapper;

    @Resource
    private IotProductMapper productMapper;

    /**
     * 分页查询物模型
     */
    public PageResult<IotThingModelRespVO> page(IotThingModelPageReqVO req) {
        PageResult<IotThingModelDO> page = mapper.selectPage(
                req,
                new LambdaQueryWrapperX<IotThingModelDO>()
                        .eqIfPresent(IotThingModelDO::getProductId, req.getProductId())
                        .eqIfPresent(IotThingModelDO::getType, req.getType())
                        .likeIfPresent(IotThingModelDO::getName, req.getName())
                        .likeIfPresent(IotThingModelDO::getIdentifier, req.getIdentifier())
                        .eq(IotThingModelDO::getDeleted, false)
                        .orderByAsc(IotThingModelDO::getType)
                        .orderByDesc(IotThingModelDO::getId)
        );

        return new PageResult<>(
                page.getList()
                        .stream()
                        .map(this::resp)
                        .collect(Collectors.toList()),
                page.getTotal()
        );
    }

    /**
     * 查询物模型列表
     */
    public List<IotThingModelRespVO> list(Long productId, Integer type) {
        return mapper.selectList(
                        new LambdaQueryWrapper<IotThingModelDO>()
                                .eq(productId != null, IotThingModelDO::getProductId, productId)
                                .eq(type != null, IotThingModelDO::getType, type)
                                .eq(IotThingModelDO::getDeleted, false)
                                .orderByAsc(IotThingModelDO::getType)
                                .orderByAsc(IotThingModelDO::getId)
                )
                .stream()
                .map(this::resp)
                .collect(Collectors.toList());
    }

    /**
     * 获取物模型详情
     */
    public IotThingModelRespVO get(Long id) {
        return resp(check(id));
    }

    /**
     * 获取产品 TSL 物模型
     */
    public IotThingModelTslRespVO tsl(Long productId) {
        IotProductDO product = productMapper.selectById(productId);

        if (product == null || Boolean.TRUE.equals(product.getDeleted())) {
            throw exception(IOT_MANAGE_PRODUCT_NOT_FOUND);
        }

        IotThingModelTslRespVO out = new IotThingModelTslRespVO();
        out.setProductId(productId);
        out.setProductKey(product.getProductKey());

        for (IotThingModelDO item : mapper.selectListByProductId(productId)) {
            Map<String, Object> body = parsed(
                    item.getType() == 1
                            ? item.getProperty()
                            : item.getType() == 2
                              ? item.getService()
                              : item.getEvent()
            );

            body.putIfAbsent("identifier", item.getIdentifier());
            body.putIfAbsent("name", item.getName());

            if (item.getDescription() != null) {
                body.putIfAbsent("description", item.getDescription());
            }

            if (item.getType() == 1) {
                out.getProperties().add(body);
            } else if (item.getType() == 2) {
                out.getServices().add(body);
            } else if (item.getType() == 3) {
                out.getEvents().add(body);
            }
        }

        return out;
    }

    /**
     * 创建物模型
     */
    @Transactional(rollbackFor = Exception.class)
    public Long create(IotThingModelSaveReqVO req) {
        IotProductDO product = productMapper.selectById(req.getProductId());

        if (product == null || Boolean.TRUE.equals(product.getDeleted())) {
            throw exception(IOT_MANAGE_PRODUCT_NOT_FOUND);
        }

        checkDuplicate(
                null,
                req.getProductId(),
                req.getIdentifier(),
                req.getType()
        );

        IotThingModelDO data = new IotThingModelDO();
        fill(data, req, product);

        mapper.insert(data);

        return data.getId();
    }

    /**
     * 更新物模型
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(IotThingModelSaveReqVO req) {
        IotThingModelDO data = check(req.getId());

        IotProductDO product = productMapper.selectById(req.getProductId());

        if (product == null || Boolean.TRUE.equals(product.getDeleted())) {
            throw exception(IOT_MANAGE_PRODUCT_NOT_FOUND);
        }

        checkDuplicate(
                data.getId(),
                req.getProductId(),
                req.getIdentifier(),
                req.getType()
        );

        fill(data, req, product);

        mapper.updateById(data);
    }

    /**
     * 删除物模型
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        mapper.deleteById(check(id));
    }

    /**
     * 校验同产品、同类型、同标识符是否重复
     */
    private void checkDuplicate(
            Long id,
            Long productId,
            String identifier,
            Integer type) {

        IotThingModelDO existing = mapper.selectOne(
                new LambdaQueryWrapper<IotThingModelDO>()
                        .eq(IotThingModelDO::getProductId, productId)
                        .eq(IotThingModelDO::getIdentifier, identifier)
                        .eq(IotThingModelDO::getType, type)
                        .eq(IotThingModelDO::getDeleted, false)
                        .last("LIMIT 1")
        );

        if (existing != null && !Objects.equals(existing.getId(), id)) {
            throw exception(IOT_MANAGE_THING_MODEL_DUPLICATE);
        }
    }

    /**
     * 校验物模型是否存在
     */
    private IotThingModelDO check(Long id) {
        IotThingModelDO data = id == null
                ? null
                : mapper.selectById(id);

        if (data == null || Boolean.TRUE.equals(data.getDeleted())) {
            throw exception(HOTEL_IOT_THING_MODEL_MANAGEMENT_376);
        }

        return data;
    }

    /**
     * 填充物模型数据
     */
    private void fill(
            IotThingModelDO data,
            IotThingModelSaveReqVO req,
            IotProductDO product) {

        data.setIdentifier(req.getIdentifier().trim());
        data.setName(req.getName().trim());
        data.setDescription(req.getDescription());

        data.setProductId(req.getProductId());
        data.setProductKey(product.getProductKey());

        data.setType(req.getType());

        data.setProperty(
                req.getProperty() == null
                        ? null
                        : JsonUtils.toJsonString(req.getProperty())
        );

        data.setService(
                req.getService() == null
                        ? null
                        : JsonUtils.toJsonString(req.getService())
        );

        data.setEvent(
                req.getEvent() == null
                        ? null
                        : JsonUtils.toJsonString(req.getEvent())
        );
    }

    /**
     * DO 转响应 VO
     */
    private IotThingModelRespVO resp(IotThingModelDO data) {
        IotThingModelRespVO resp = new IotThingModelRespVO();

        resp.setId(data.getId());
        resp.setIdentifier(data.getIdentifier());
        resp.setName(data.getName());
        resp.setDescription(data.getDescription());

        resp.setProductId(data.getProductId());
        resp.setProductKey(data.getProductKey());

        resp.setType(data.getType());

        resp.setProperty(parse(data.getProperty()));
        resp.setService(parse(data.getService()));
        resp.setEvent(parse(data.getEvent()));

        resp.setCreateTime(data.getCreateTime());

        if (resp.getProperty() instanceof Map) {
            Object dataType = ((Map<?, ?>) resp.getProperty()).get("dataType");

            if (dataType != null) {
                resp.setDataType(String.valueOf(dataType));
            }
        }

        return resp;
    }

    /**
     * JSON 字符串转换为对象
     */
    private Object parse(String json) {
        if (json == null || json.trim().isEmpty()) {
            return null;
        }

        try {
            return JsonUtils.parseObject(json, Object.class);
        } catch (Exception e) {
            return json;
        }
    }

    /**
     * JSON 字符串转换为 Map
     */
    @SuppressWarnings("unchecked")
    private Map<String, Object> parsed(String json) {
        Object value = parse(json);

        return value instanceof Map
                ? new LinkedHashMap<>((Map<String, Object>) value)
                : new LinkedHashMap<>();
    }

}
