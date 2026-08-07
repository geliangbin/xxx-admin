package com.nexloko.lkl.module.hotel.service.floor;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.module.hotel.controller.admin.floor.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.build.BuildDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.floor.FloorDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.mysql.build.BuildMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.floor.FloorMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import com.nexloko.lkl.module.hotel.util.HotelUniqueCodeUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.util.*;
import java.util.stream.Collectors;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.*;

/**
 * 楼层 Service 实现类
 *
 * @author 耐克斯
 */
@Service
@Validated
@Slf4j
public class FloorServiceImpl implements FloorService {


    /**
     * 批量添加最大数量
     */
    private static final int MAX_BATCH_ADD_COUNT = 200;

    /** 唯一编码碰撞时的最大重试次数。 */
    private static final int CODE_GENERATE_MAX_RETRY = 32;

    private static final String FLOOR_CODE_UNIQUE_INDEX = "uk_h_floor_code";

    @Resource
    private FloorMapper floorMapper;

    @Resource
    private BuildMapper buildMapper;

    @Resource
    private RoomMapper roomMapper;

    @Override
    public Long createFloor(FloorSaveReqVO createReqVO) {
        // 1. 校验楼栋是否存在
        validateBuildExists(createReqVO.getBuildId());

        // 2. 校验同楼栋下楼层号是否重复
        validateFloorNumberUnique(createReqVO.getBuildId(), createReqVO.getFloorNumber(), null);

        // 3. 新增。code 由后端统一生成，前端不能指定。
        FloorDO floor = BeanUtils.toBean(createReqVO, FloorDO.class);
        floor.setCode(null);
        floor.setBitNumber(resolveFloorBitNumberForCreate(
                createReqVO.getStoreId(),
                createReqVO.getBuildId(),
                createReqVO.getBitNumber()
        ));
        insertFloorWithGeneratedCode(floor);
        return floor.getId();
    }

    /**
     * 批量创建楼层
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Integer batchAddFloors(FloorBatchSaveReqVO batchReqVO) {
        // 1. 校验楼栋是否存在
        validateBuildExists(batchReqVO.getBuildId());

        // 2. 校验起始楼层和结束楼层
        if (batchReqVO.getStartFloor() > batchReqVO.getEndFloor()) {
            throw exception(FLOOR_BATCH_START_GREATER_THAN_END);
        }

        // 3. 排除楼层集合
        Set<Integer> excludeSet = new HashSet<>();
        if (CollUtil.isNotEmpty(batchReqVO.getExcludeFloors())) {
            excludeSet.addAll(batchReqVO.getExcludeFloors());
        }

        // 4. 生成待新增楼层号列表
        List<Integer> floorNumbers = new ArrayList<>();
        for (int i = batchReqVO.getStartFloor(); i <= batchReqVO.getEndFloor(); i++) {
            if (excludeSet.contains(i)) {
                continue;
            }
            floorNumbers.add(i);
        }

        if (CollUtil.isEmpty(floorNumbers)) {
            throw exception(FLOOR_BATCH_EMPTY);
        }

        // 5. 查询当前楼栋下已存在的楼层号
        List<FloorDO> existsList = floorMapper.selectList(
                Wrappers.<FloorDO>lambdaQuery()
                        .eq(FloorDO::getBuildId, batchReqVO.getBuildId())
                        .in(FloorDO::getFloorNumber, floorNumbers)
        );

        if (CollUtil.isNotEmpty(existsList)) {
            String existsFloorNumbers = existsList.stream()
                    .map(FloorDO::getFloorNumber)
                    .sorted()
                    .map(String::valueOf)
                    .collect(Collectors.joining("、"));

            throw exception(
                    FLOOR_BATCH_EXISTS.getCode(),
                    "以下楼层已存在，不能重复添加：" + existsFloorNumbers
            );
        }

        // 6. 处理楼层名称前后缀
        String prefix = batchReqVO.getPrefix() == null ? "" : batchReqVO.getPrefix().trim();
        String suffix = batchReqVO.getSuffix() == null ? "楼" : batchReqVO.getSuffix().trim();

        // 7. 组装批量新增数据。
        // 楼层映射编号是门锁协议 1~16 的“角标序号”，不是实际楼层号。
        Map<Integer, String> floorBitNumberMap = allocateBatchFloorBitNumbers(
                batchReqVO.getStoreId(),
                batchReqVO.getBuildId(),
                floorNumbers
        );

        List<FloorDO> floorList = new ArrayList<>();
        for (Integer floorNumber : floorNumbers) {
            FloorDO floor = new FloorDO();
            floor.setStoreId(batchReqVO.getStoreId());
            floor.setBuildId(batchReqVO.getBuildId());
            floor.setFloorNumber(floorNumber);
            floor.setBitNumber(floorBitNumberMap.get(floorNumber));
            floor.setName(prefix + floorNumber + suffix);
            floor.setDescription(batchReqVO.getDescription());
            floor.setRemark(batchReqVO.getRemark());
            floorList.add(floor);
        }

        // 8. 逐条生成唯一编码并插入。最多 200 条，逐条插入可精确处理编码碰撞。
        for (FloorDO floor : floorList) {
            insertFloorWithGeneratedCode(floor);
        }

        return floorList.size();
    }

    @Override
    public void updateFloor(FloorSaveReqVO updateReqVO) {
        // 1. 校验楼层是否存在
        validateFloorExists(updateReqVO.getId());

        // 2. 校验楼栋是否存在
        validateBuildExists(updateReqVO.getBuildId());

        // 3. 校验同楼栋下楼层号是否重复（排除自己）
        validateFloorNumberUnique(updateReqVO.getBuildId(), updateReqVO.getFloorNumber(), updateReqVO.getId());

        // 4. 更新。映射编号为空时保留旧值；旧值也为空时自动分配 1~16 未占用编号。
        FloorDO oldFloor = floorMapper.selectById(updateReqVO.getId());
        FloorDO updateObj = BeanUtils.toBean(updateReqVO, FloorDO.class);
        updateObj.setBitNumber(resolveFloorBitNumberForUpdate(
                updateReqVO.getStoreId(),
                updateReqVO.getBuildId(),
                updateReqVO.getBitNumber(),
                oldFloor == null ? null : oldFloor.getBitNumber(),
                updateReqVO.getId()
        ));
        int updateCount = floorMapper.updateById(updateObj);
        if (updateCount <= 0) {
            throw exception(FLOOR_UPDATE_FAILED);
        }
    }


    private void validateFloorExists(Long id) {
        if (floorMapper.selectById(id) == null) {
            throw exception(FLOOR_NOT_EXISTS);
        }
    }

    private void validateBuildExists(Long buildId) {
        BuildDO buildDO = buildMapper.selectById(buildId);
        if (buildDO == null) {
            throw exception(BUILD_NOT_EXISTS);
        }
    }

    /**
     * 校验同一楼栋下楼层号是否重复
     *
     * @param buildId     楼栋ID
     * @param floorNumber 楼层号
     * @param excludeId   排除的ID，新增传 null，修改传当前记录ID
     */
    private void validateFloorNumberUnique(Long buildId, Integer floorNumber, Long excludeId) {
        FloorDO floorDO = floorMapper.selectOne(
                Wrappers.<FloorDO>lambdaQuery()
                        .eq(FloorDO::getBuildId, buildId)
                        .eq(FloorDO::getFloorNumber, floorNumber)
                        .ne(excludeId != null, FloorDO::getId, excludeId)
                        .last("limit 1")
        );
        if (floorDO != null) {
            throw exception(
                    FLOOR_NUMBER_EXISTS.getCode(),
                    "该楼栋下楼层号【" + floorNumber + "】已存在，请勿重复操作"
            );
        }
    }



    @Override
    public List<FloorDO> getFloorListByStoreId(Long storeId) {
        if (storeId == null) {
            return Collections.emptyList();
        }

        // 1. 先根据门店ID查询楼栋列表
        List<BuildDO> buildList = buildMapper.selectListByStoreId(storeId);
        if (CollUtil.isEmpty(buildList)) {
            return Collections.emptyList();
        }

        // 2. 提取楼栋ID
        List<Long> buildIds = buildList.stream()
                .map(BuildDO::getId)
                .collect(Collectors.toList());

        // 3. 根据楼栋ID列表查询楼层列表
        return floorMapper.selectListByBuildIds(buildIds);
    }

    //==========================================================================


    /**
     * 新增楼层
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createFloor(FloorCreateReqVO reqVO) {
        validateStoreId(reqVO.getStoreId());
        validateBuildBelongsToStore(reqVO.getBuildId(), reqVO.getStoreId());
        validateFloorUniqueForCreate(reqVO.getStoreId(), reqVO.getBuildId(), reqVO.getFloorNumber());

        FloorDO floor = BeanUtils.toBean(reqVO, FloorDO.class);
        floor.setStoreId(reqVO.getStoreId());
        floor.setCode(null);

        floor.setBitNumber(resolveFloorBitNumberForCreate(
                reqVO.getStoreId(),
                reqVO.getBuildId(),
                reqVO.getBitNumber()
        ));

        insertFloorWithGeneratedCode(floor);
        return floor.getId();
    }

    /**
     * 修改楼层
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateFloor(FloorUpdateReqVO reqVO) {
        validateStoreId(reqVO.getStoreId());

        FloorDO oldFloor = validateFloorBelongsToStore(reqVO.getId(), reqVO.getStoreId());

        validateBuildBelongsToStore(reqVO.getBuildId(), reqVO.getStoreId());
        validateFloorUniqueForUpdate(
                reqVO.getStoreId(),
                reqVO.getBuildId(),
                reqVO.getFloorNumber(),
                oldFloor.getId()
        );

        FloorDO updateObj = BeanUtils.toBean(reqVO, FloorDO.class);
        updateObj.setStoreId(reqVO.getStoreId());
        updateObj.setCode(null); // 唯一编码创建后不可修改

        updateObj.setBitNumber(resolveFloorBitNumberForUpdate(
                reqVO.getStoreId(),
                reqVO.getBuildId(),
                reqVO.getBitNumber(),
                oldFloor.getBitNumber(),
                oldFloor.getId()
        ));

        LambdaUpdateWrapper<FloorDO> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(FloorDO::getId, reqVO.getId())
                .eq(FloorDO::getStoreId, reqVO.getStoreId())
                .set(FloorDO::getBuildId, reqVO.getBuildId())
                .set(FloorDO::getFloorNumber, reqVO.getFloorNumber())
                .set(FloorDO::getBitNumber, updateObj.getBitNumber())
                .set(FloorDO::getName, reqVO.getName())
                .set(FloorDO::getDescription, reqVO.getDescription())
                .set(FloorDO::getRemark, reqVO.getRemark());

        int updateCount = floorMapper.update(null, updateWrapper);
        if (updateCount <= 0) {
            throw exception(FLOOR_NOT_EXISTS);
        }

    }

    /**
     * 删除楼层
     *
     * 规则：
     * 1. storeId 必须不能为空
     * 2. 楼层必须存在，并且必须属于当前门店
     * 3. 如果楼层下已经有关联房间，不允许删除
     * 4. 最终删除 SQL 必须带 id + storeId，防止误删其他门店数据
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteFloor(Long id, Long storeId) {
        // 1. 校验门店 ID
        validateStoreId(storeId);

        // 2. 校验楼层是否存在，并且是否属于当前门店
        FloorDO floor = validateFloorBelongsToStore(id, storeId);
        if (floor == null) {
            throw exception(FLOOR_NOT_EXISTS);
        }

        // 3. 校验楼层下是否已经存在房间
        validateFloorCanDelete(id, storeId);

        // 4. 按 id + storeId 执行逻辑删除
        int updateCount = floorMapper.deleteByIdAndStoreId(id, storeId);

        // 5. 删除失败处理
        if (updateCount <= 0) {
            throw exception(FLOOR_DELETE_FAILED);
        }
    }

    /**
     * 校验楼层是否允许删除
     *
     * 规则：
     * 1. floorId 不能为空
     * 2. storeId 不能为空
     * 3. 只统计当前门店下、当前楼层下、未删除的房间
     * 4. 只要存在有效房间，就不允许删除楼层
     *
     * @param floorId 楼层 ID
     * @param storeId 门店 ID
     */
    private void validateFloorCanDelete(Long floorId, Long storeId) {
        if (floorId == null) {
            throw exception(FLOOR_NOT_EXISTS);
        }

        if (storeId == null) {
            throw exception(STORE_ID_REQUIRED);
        }

        Long roomCount = roomMapper.selectCount(new LambdaQueryWrapper<RoomDO>()
                .eq(RoomDO::getStoreId, storeId)
                .eq(RoomDO::getFloorId, floorId)
                .eq(RoomDO::getDeleted, false));

        log.info("[validateFloorCanDelete][floorId({}), storeId({}), roomCount({})]",
                floorId, storeId, roomCount);

        if (roomCount != null && roomCount > 0) {
            throw exception(FLOOR_HAS_RELATED_ROOM);
        }
    }



    /**
     * 批量删除楼层
     *
     * 逻辑校验：
     * 1. storeId 必须有效；
     * 2. 所有楼层必须属于当前门店；
     * 3. 任意楼层下存在有效房间时，不允许批量删除；
     * 4. 删除 SQL 必须带 id + storeId，避免跨门店误删；
     * 5. 全部校验通过后再逐条删除，任意失败会事务回滚。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteFloorList(Collection<Long> ids, Long storeId) {
        validateStoreId(storeId);

        if (CollUtil.isEmpty(ids)) {
            return;
        }

        List<Long> floorIds = ids.stream()
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());

        if (CollUtil.isEmpty(floorIds)) {
            return;
        }

        Long count = floorMapper.selectCountByIdsAndStoreId(floorIds, storeId);
        if (!Objects.equals(count, Long.valueOf(floorIds.size()))) {
            throw exception(FLOOR_NOT_BELONG_STORE);
        }

        for (Long floorId : floorIds) {
            validateFloorCanDelete(floorId, storeId);
        }

        for (Long floorId : floorIds) {
            int updateCount = floorMapper.deleteByIdAndStoreId(floorId, storeId);
            if (updateCount <= 0) {
                throw exception(FLOOR_DELETE_FAILED);
            }
        }
    }

    /**
     * 获得楼层详情
     */
    @Override
    public FloorDO getFloor(Long id, Long storeId) {
        validateStoreId(storeId);
        return validateFloorBelongsToStore(id, storeId);
    }

    /**
     * 获得楼层分页
     */
    @Override
    public PageResult<FloorDO> getFloorPage(FloorPageReqVO reqVO) {
        validateStoreId(reqVO.getStoreId());

        if (reqVO.getBuildId() != null) {
            validateBuildBelongsToStore(reqVO.getBuildId(), reqVO.getStoreId());
        }

        return floorMapper.selectPage(reqVO);
    }

    /**
     * 获得楼层导出列表
     */
    @Override
    public List<FloorDO> getFloorList(FloorPageReqVO reqVO) {
        validateStoreId(reqVO.getStoreId());

        if (reqVO.getBuildId() != null) {
            validateBuildBelongsToStore(reqVO.getBuildId(), reqVO.getStoreId());
        }

        return floorMapper.selectList(reqVO);
    }




    /**
     * 批量添加楼层
     */
    /**
     * 批量添加楼层
     *
     * 新逻辑：
     * 1. 根据 startFloor、endFloor 生成完整楼层范围
     * 2. 排除 excludeFloors 中的楼层
     * 3. 查询数据库中已经存在的楼层
     * 4. 已存在的楼层跳过
     * 5. 剩余楼层正常新增
     * 6. 如果最终一个都不能新增，则抛出异常
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public FloorBatchAddRespVO batchAddFloors(FloorBatchAddReqVO reqVO) {
        // 1. 基础校验
        validateStoreId(reqVO.getStoreId());
        validateBuildBelongsToStore(reqVO.getBuildId(), reqVO.getStoreId());
        validateBatchFloorRange(reqVO);

        // 2. 构建完整楼层范围
        List<Integer> allFloorNumbers = buildAllFloorNumbers(reqVO);

        if (CollUtil.isEmpty(allFloorNumbers)) {
            throw exception(FLOOR_BATCH_NOTHING_TO_ADD, "楼层范围为空");
        }

        // 3. 规范化排除楼层：去重、排序、只保留范围内的楼层
        List<Integer> excludeFloors = normalizeExcludeFloors(reqVO.getExcludeFloors(), allFloorNumbers);

        Set<Integer> excludeSet = new HashSet<>(excludeFloors);

        // 4. 得到排除之后的候选楼层
        List<Integer> candidateFloors = allFloorNumbers.stream()
                .filter(floorNumber -> !excludeSet.contains(floorNumber))
                .collect(Collectors.toList());

        // 5. 如果排除之后一个都没有，直接失败
        if (CollUtil.isEmpty(candidateFloors)) {
            String message = "当前范围内的楼层已全部被排除，排除楼层：" + formatFloorNumbers(excludeFloors);
            throw exception(FLOOR_BATCH_NOTHING_TO_ADD, message);
        }

        // 6. 查询数据库中已经存在的楼层
        List<FloorDO> existingFloorList = floorMapper.selectExistingFloors(
                reqVO.getStoreId(),
                reqVO.getBuildId(),
                candidateFloors
        );

        List<Integer> existingFloors = existingFloorList.stream()
                .map(FloorDO::getFloorNumber)
                .filter(Objects::nonNull)
                .distinct()
                .sorted()
                .collect(Collectors.toList());

        Set<Integer> existingSet = new HashSet<>(existingFloors);

        // 7. 最终可新增楼层 = 候选楼层 - 已存在楼层
        List<Integer> addFloors = candidateFloors.stream()
                .filter(floorNumber -> !existingSet.contains(floorNumber))
                .collect(Collectors.toList());

        // 8. 如果最终一个都无法新增，提示失败
        if (CollUtil.isEmpty(addFloors)) {
            StringBuilder message = new StringBuilder();

            if (CollUtil.isNotEmpty(excludeFloors)) {
                message.append("已排除楼层：")
                        .append(formatFloorNumbers(excludeFloors))
                        .append("；");
            }

            if (CollUtil.isNotEmpty(existingFloors)) {
                message.append("已存在楼层：")
                        .append(formatFloorNumbers(existingFloors))
                        .append("；");
            }

            if (message.length() == 0) {
                message.append("没有可添加的楼层");
            }

            throw exception(FLOOR_BATCH_NOTHING_TO_ADD, message.toString());
        }

        // 9. 插入可新增楼层。
        // 楼层映射编号是门锁协议 1~16 的“角标序号”，不能再默认等于实际楼层号。
        Map<Integer, String> floorBitNumberMap = allocateBatchFloorBitNumbers(
                reqVO.getStoreId(),
                reqVO.getBuildId(),
                addFloors
        );

        int count = 0;
        List<Integer> realAddedFloors = new ArrayList<>();
        List<Integer> duplicateDuringInsertFloors = new ArrayList<>();

        for (Integer floorNumber : addFloors) {
            FloorDO floor = FloorDO.builder()
                    .storeId(reqVO.getStoreId())
                    .buildId(reqVO.getBuildId())
                    .floorNumber(floorNumber)
                    .bitNumber(floorBitNumberMap.get(floorNumber))
                    .name(buildFloorName(reqVO.getPrefix(), floorNumber, reqVO.getSuffix()))
                    .description(reqVO.getDescription())
                    .remark(reqVO.getRemark())
                    .build();

            try {
                insertFloorWithGeneratedCode(floor);
                count++;
                realAddedFloors.add(floorNumber);
            } catch (DuplicateKeyException ex) {
                // 并发或者历史唯一索引导致的重复，这里跳过，不让整个批量添加直接系统异常
                duplicateDuringInsertFloors.add(floorNumber);
            }
        }
      // 把插入时发现的重复也合并到已存在列表
        if (CollUtil.isNotEmpty(duplicateDuringInsertFloors)) {
            existingFloors = new ArrayList<>(existingFloors);
            existingFloors.addAll(duplicateDuringInsertFloors);
            existingFloors = existingFloors.stream()
                    .filter(Objects::nonNull)
                    .distinct()
                    .sorted()
                    .collect(Collectors.toList());
        }

          // 如果最终一个都没有添加成功，则提示失败
        if (count == 0) {
            StringBuilder message = new StringBuilder();

            if (CollUtil.isNotEmpty(excludeFloors)) {
                message.append("已排除楼层：")
                        .append(formatFloorNumbers(excludeFloors))
                        .append("；");
            }

            if (CollUtil.isNotEmpty(existingFloors)) {
                message.append("已存在楼层：")
                        .append(formatFloorNumbers(existingFloors))
                        .append("；");
            }

            if (message.length() == 0) {
                message.append("没有可添加的楼层");
            }

            throw exception(FLOOR_BATCH_NOTHING_TO_ADD, message.toString());
        }

     // 10. 返回批量添加结果
        FloorBatchAddRespVO respVO = new FloorBatchAddRespVO();
        respVO.setStoreId(reqVO.getStoreId());
        respVO.setBuildId(reqVO.getBuildId());
        respVO.setStartFloor(reqVO.getStartFloor());
        respVO.setEndFloor(reqVO.getEndFloor());
        respVO.setTotalRangeCount(allFloorNumbers.size());
        respVO.setExcludeCount(excludeFloors.size());
        respVO.setExistingCount(existingFloors.size());
        respVO.setAddCount(count);
        respVO.setExcludeFloors(excludeFloors);
        respVO.setExistingFloors(existingFloors);
        respVO.setAddedFloors(realAddedFloors);
        respVO.setMessage(buildBatchAddSuccessMessage(realAddedFloors, excludeFloors, existingFloors));

        return respVO;
    }


    /**
     * 为楼层生成固定 6 位十进制唯一编码并插入。
     *
     * <p>并发安全依赖数据库唯一索引 {@code uk_h_floor_code}；
     * 若随机候选值发生碰撞，只重试编码，不吞掉其它唯一约束异常。</p>
     */
    private void insertFloorWithGeneratedCode(FloorDO floor) {
        for (int retry = 1; retry <= CODE_GENERATE_MAX_RETRY; retry++) {
            floor.setId(null);
            floor.setCode(HotelUniqueCodeUtils.generateThreeByteDecimalCode());

            try {
                int insertCount = floorMapper.insert(floor);
                if (insertCount <= 0 || floor.getId() == null) {
                    throw exception(FLOOR_CREATE_FAILED);
                }

                log.info("[楼层唯一编码][生成成功][floorId={}, storeId={}, buildId={}, code={}, retry={}]",
                        floor.getId(), floor.getStoreId(), floor.getBuildId(), floor.getCode(), retry);
                return;
            } catch (DuplicateKeyException ex) {
                if (!HotelUniqueCodeUtils.isDuplicateForIndex(ex, FLOOR_CODE_UNIQUE_INDEX)) {
                    throw ex;
                }

                log.warn("[楼层唯一编码][发生碰撞，准备重试][storeId={}, buildId={}, code={}, retry={}]",
                        floor.getStoreId(), floor.getBuildId(), floor.getCode(), retry);
            }
        }

        throw exception(FLOOR_CODE_GENERATE_FAILED);
    }

    /**
     * 构建完整楼层范围
     *
     * 示例：
     * startFloor = 1
     * endFloor = 5
     * result = [1, 2, 3, 4, 5]
     */
    private List<Integer> buildAllFloorNumbers(FloorBatchAddReqVO reqVO) {
        List<Integer> result = new ArrayList<>();

        for (int floor = reqVO.getStartFloor(); floor <= reqVO.getEndFloor(); floor++) {
            result.add(floor);
        }

        return result;
    }


    /**
     * 格式化楼层号集合
     */
    private String formatFloorNumbers(Collection<Integer> floorNumbers) {
        if (CollUtil.isEmpty(floorNumbers)) {
            return "无";
        }

        return floorNumbers.stream()
                .filter(Objects::nonNull)
                .distinct()
                .sorted()
                .map(this::formatFloorNumber)
                .collect(Collectors.joining("、"));
    }

    /**
     * 构建批量添加成功提示
     */
    private String buildBatchAddSuccessMessage(
            List<Integer> addFloors,
            List<Integer> excludeFloors,
            List<Integer> existingFloors) {

        StringBuilder message = new StringBuilder();

        message.append("批量添加成功，新增 ")
                .append(addFloors.size())
                .append(" 个楼层");

        if (CollUtil.isNotEmpty(addFloors)) {
            message.append("，新增楼层：")
                    .append(formatFloorNumbers(addFloors));
        }

        if (CollUtil.isNotEmpty(excludeFloors)) {
            message.append("；已跳过排除楼层：")
                    .append(formatFloorNumbers(excludeFloors));
        }

        if (CollUtil.isNotEmpty(existingFloors)) {
            message.append("；已跳过已存在楼层：")
                    .append(formatFloorNumbers(existingFloors));
        }

        return message.toString();
    }



    /**
     * 格式化楼层号
     *
     * 1  -> 1
     * 8  -> 8
     * -1 -> B1
     */
    private String formatFloorNumber(Integer floorNumber) {
        if (floorNumber == null) {
            return "";
        }

        if (floorNumber < 0) {
            return "B" + Math.abs(floorNumber);
        }

        return String.valueOf(floorNumber);
    }


    /**
     * 校验门店 ID
     */
    private void validateStoreId(Long storeId) {
        if (storeId == null) {
            throw exception(STORE_ID_REQUIRED);
        }
    }

    /**
     * 校验楼栋是否属于当前门店
     */
    private BuildDO validateBuildBelongsToStore(Long buildId, Long storeId) {
        if (buildId == null) {
            throw exception(FLOOR_BUILD_ID_REQUIRED);
        }

        if (storeId == null) {
            throw exception(STORE_ID_REQUIRED);
        }

        BuildDO build = buildMapper.selectByIdAndStoreId(buildId, storeId);
        if (build == null) {
            throw exception(BUILD_NOT_BELONG_STORE);
        }

        return build;
    }

    /**
     * 校验楼层是否属于当前门店
     */
    private FloorDO validateFloorBelongsToStore(Long floorId, Long storeId) {
        if (floorId == null) {
            throw exception(FLOOR_NOT_EXISTS);
        }

        FloorDO floor = floorMapper.selectByIdAndStoreId(floorId, storeId);
        if (floor == null) {
            throw exception(FLOOR_NOT_BELONG_STORE);
        }

        return floor;
    }

    /**
     * 新增时校验楼层唯一
     */
    private void validateFloorUniqueForCreate(Long storeId, Long buildId, Integer floorNumber) {
        FloorDO floor = floorMapper.selectByStoreIdAndBuildIdAndFloorNumber(storeId, buildId, floorNumber);
        if (floor != null) {
            throw exception(FLOOR_DUPLICATE);
        }
    }

    /**
     * 修改时校验楼层唯一
     */
    private void validateFloorUniqueForUpdate(Long storeId, Long buildId, Integer floorNumber, Long excludeId) {
        FloorDO floor = floorMapper.selectDuplicateForUpdate(storeId, buildId, floorNumber, excludeId);
        if (floor != null) {
            throw exception(FLOOR_DUPLICATE);
        }
    }

    /**
     * 校验批量添加楼层范围
     */
    private void validateBatchFloorRange(FloorBatchAddReqVO reqVO) {
        Integer startFloor = reqVO.getStartFloor();
        Integer endFloor = reqVO.getEndFloor();

        if (startFloor == null || endFloor == null || endFloor < startFloor) {
            throw exception(FLOOR_BATCH_RANGE_ERROR);
        }

        int total = endFloor - startFloor + 1;
        if (total > MAX_BATCH_ADD_COUNT) {
            throw exception(FLOOR_BATCH_TOO_MANY);
        }
    }

    /**
     * 构建批量楼层号
     */
    private List<Integer> buildBatchFloorNumbers(FloorBatchAddReqVO reqVO) {
        Set<Integer> excludeSet = reqVO.getExcludeFloors() == null
                ? Collections.emptySet()
                : new HashSet<>(reqVO.getExcludeFloors());

        List<Integer> result = new ArrayList<>();

        for (int floor = reqVO.getStartFloor(); floor <= reqVO.getEndFloor(); floor++) {
            if (!excludeSet.contains(floor)) {
                result.add(floor);
            }
        }

        if (result.size() > MAX_BATCH_ADD_COUNT) {
            throw exception(FLOOR_BATCH_TOO_MANY);
        }

        return result;
    }

    /**
     * 解析并规范化楼层协议映射编号。
     *
     * 重点：
     * 1. h_floor.bit_number 表示门锁协议里的楼层角标序号，只允许 1~16；
     * 2. 它不是真实楼层号。比如真实楼层是 8 楼，但它可能是当前楼栋的第 2 个可开楼层，
     *    那么 bit_number 应该是 02，楼层卡 A4 楼层掩码应该写 0002；
     * 3. 旧逻辑把 8 楼默认写成 08，会导致楼层卡刷卡时只给 bit8 权限，门锁若存的是角标 02 就会拒开。
     */
    private String normalizeProtocolFloorBitNumber(String rawBitNumber) {
        if (StrUtil.isBlank(rawBitNumber)) {
            return null;
        }

        String text = StrUtil.trim(rawBitNumber);
        if (!text.matches("\\d+")) {
            throw exception(FLOOR_BIT_NUMBER_RANGE_ERROR);
        }

        int bitNumber;
        try {
            bitNumber = Integer.parseInt(text);
        } catch (NumberFormatException ex) {
            throw exception(FLOOR_BIT_NUMBER_RANGE_ERROR);
        }

        if (bitNumber < 1 || bitNumber > 16) {
            throw exception(FLOOR_BIT_NUMBER_RANGE_ERROR);
        }

        return String.format(Locale.ROOT, "%02d", bitNumber);
    }

    private String safeNormalizeExistingProtocolFloorBitNumber(String rawBitNumber, Long floorId) {
        if (StrUtil.isBlank(rawBitNumber)) {
            return null;
        }
        try {
            return normalizeProtocolFloorBitNumber(rawBitNumber);
        } catch (RuntimeException ex) {
            log.warn("【楼层映射编号】发现历史非法数据，已跳过并等待重新分配：floorId={}, bitNumber={}", floorId, rawBitNumber);
            return null;
        }
    }

    private String resolveFloorBitNumberForCreate(Long storeId, Long buildId, String reqBitNumber) {
        String bitNumber = normalizeProtocolFloorBitNumber(reqBitNumber);
        if (StrUtil.isBlank(bitNumber)) {
            bitNumber = nextAvailableFloorBitNumber(storeId, buildId, null);
        }
        validateFloorBitNumberUnique(storeId, buildId, bitNumber, null);
        return bitNumber;
    }

    private String resolveFloorBitNumberForUpdate(Long storeId, Long buildId, String reqBitNumber, String oldBitNumber, Long excludeId) {
        String bitNumber = normalizeProtocolFloorBitNumber(reqBitNumber);

        // 修改时如果前端留空，优先保留原来的合法映射，避免改楼层名称/描述时把已下发到门锁的映射编号改掉。
        if (StrUtil.isBlank(bitNumber)) {
            bitNumber = safeNormalizeExistingProtocolFloorBitNumber(oldBitNumber, excludeId);
        }
        if (StrUtil.isBlank(bitNumber)) {
            bitNumber = nextAvailableFloorBitNumber(storeId, buildId, excludeId);
        }

        validateFloorBitNumberUnique(storeId, buildId, bitNumber, excludeId);
        return bitNumber;
    }

    private Map<Integer, String> allocateBatchFloorBitNumbers(Long storeId, Long buildId, List<Integer> floorNumbers) {
        if (CollUtil.isEmpty(floorNumbers)) {
            return Collections.emptyMap();
        }

        Set<Integer> used = loadUsedFloorBitNumbers(storeId, buildId, null);
        Map<Integer, String> result = new LinkedHashMap<>();

        for (Integer floorNumber : floorNumbers) {
            Integer next = null;
            for (int i = 1; i <= 16; i++) {
                if (!used.contains(i)) {
                    next = i;
                    break;
                }
            }

            if (next == null) {
                throw exception(FLOOR_BIT_NUMBER_NOT_AVAILABLE);
            }

            used.add(next);
            result.put(floorNumber, String.format(Locale.ROOT, "%02d", next));
        }

        return result;
    }

    private String nextAvailableFloorBitNumber(Long storeId, Long buildId, Long excludeId) {
        Set<Integer> used = loadUsedFloorBitNumbers(storeId, buildId, excludeId);
        for (int i = 1; i <= 16; i++) {
            if (!used.contains(i)) {
                return String.format(Locale.ROOT, "%02d", i);
            }
        }
        throw exception(FLOOR_BIT_NUMBER_NOT_AVAILABLE);
    }

    private Set<Integer> loadUsedFloorBitNumbers(Long storeId, Long buildId, Long excludeId) {
        List<FloorDO> floors = floorMapper.selectListByStoreIdAndBuildId(storeId, buildId);
        Set<Integer> used = new LinkedHashSet<>();

        if (CollUtil.isEmpty(floors)) {
            return used;
        }

        for (FloorDO floor : floors) {
            if (floor == null || Objects.equals(floor.getId(), excludeId)) {
                continue;
            }

            String normalized = safeNormalizeExistingProtocolFloorBitNumber(floor.getBitNumber(), floor.getId());
            if (StrUtil.isBlank(normalized)) {
                continue;
            }
            used.add(Integer.parseInt(normalized));
        }

        return used;
    }

    private void validateFloorBitNumberUnique(Long storeId, Long buildId, String bitNumber, Long excludeId) {
        if (StrUtil.isBlank(bitNumber)) {
            throw exception(FLOOR_BIT_NUMBER_RANGE_ERROR);
        }

        List<FloorDO> floors = floorMapper.selectListByStoreIdAndBuildId(storeId, buildId);
        if (CollUtil.isEmpty(floors)) {
            return;
        }

        for (FloorDO floor : floors) {
            if (floor == null || Objects.equals(floor.getId(), excludeId)) {
                continue;
            }

            String existsBitNumber = safeNormalizeExistingProtocolFloorBitNumber(floor.getBitNumber(), floor.getId());
            if (bitNumber.equals(existsBitNumber)) {
                throw exception(FLOOR_BIT_NUMBER_DUPLICATE);
            }
        }
    }

    /**
     * 构建楼层名称
     *
     * prefix = F
     * suffix = 楼
     * floor = 8
     * result = F8楼
     */
    private String buildFloorName(String prefix, Integer floorNumber, String suffix) {
        String realPrefix = StrUtil.blankToDefault(prefix, "");
        String realSuffix = StrUtil.blankToDefault(suffix, "楼");

        if (floorNumber == null) {
            return realPrefix + realSuffix;
        }

        if (floorNumber < 0) {
            return realPrefix + "B" + Math.abs(floorNumber) + realSuffix;
        }

        return realPrefix + floorNumber + realSuffix;
    }


    /**
     * 规范化排除楼层
     *
     * 作用：
     * 1. 去重
     * 2. 排序
     * 3. 只保留当前楼层范围内的数字
     */
    private List<Integer> normalizeExcludeFloors(List<Integer> excludeFloors, List<Integer> allFloorNumbers) {
        if (CollUtil.isEmpty(excludeFloors)) {
            return Collections.emptyList();
        }

        Set<Integer> rangeSet = new HashSet<>(allFloorNumbers);

        return excludeFloors.stream()
                .filter(Objects::nonNull)
                .filter(rangeSet::contains)
                .distinct()
                .sorted()
                .collect(Collectors.toList());
    }



}