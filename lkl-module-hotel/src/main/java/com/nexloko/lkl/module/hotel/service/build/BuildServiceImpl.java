package com.nexloko.lkl.module.hotel.service.build;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.module.hotel.controller.admin.build.vo.BuildBatchCreateReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.build.vo.BuildBatchItemReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.build.vo.BuildPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.build.vo.BuildSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.build.BuildDO;
import com.nexloko.lkl.module.hotel.dal.mysql.build.BuildMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.floor.FloorMapper;
import com.nexloko.lkl.module.hotel.util.HotelUniqueCodeUtils;
import com.nexloko.lkl.module.hotel.util.ProtocolBitNumberUtils;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.*;

/**
 * 楼栋 Service 实现类
 *
 * 重点：
 * 1. 所有单条查询、修改、删除，都必须携带 storeId
 * 2. 不再使用 selectById / updateById / deleteById 直接操作
 * 3. 统一改成 id + storeId 操作，保证 SQL 层门店隔离
 *
 * @author jack
 */
@Service
@Validated
@Slf4j
public class BuildServiceImpl implements BuildService {

    /** 唯一编码发生碰撞时的最大重试次数。 */
    private static final int CODE_GENERATE_MAX_RETRY = 32;

    private static final String BUILD_CODE_UNIQUE_INDEX = "uk_h_build_code";

    @Resource
    private UserStoreService userStoreService;

    @Resource
    private BuildMapper buildMapper;

    @Resource
    private FloorMapper floorMapper;

    /**
     * 新增楼栋
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createBuild(BuildSaveReqVO createReqVO) {
        // 1. 校验门店 ID
        validateStoreIdRequired(createReqVO.getStoreId());

        // 2. 校验楼栋名称是否重复
        validateBuildNameUnique(createReqVO.getStoreId(), createReqVO.getName(), null);

        // 3. 转换对象。code 始终由后端生成，忽略前端传入值。
        BuildDO build = BeanUtils.toBean(createReqVO, BuildDO.class);
        build.setCode(null);
        build.setBitNumber(resolveBuildBitNumberForCreate(createReqVO.getStoreId(), createReqVO.getBitNumber()));

        // 4. 生成固定 6 位编码并插入；数据库唯一索引负责并发兜底。
        insertBuildWithGeneratedCode(build);
        return build.getId();
    }

    /**
     * 批量新增楼栋
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void batchCreateBuild(BuildBatchCreateReqVO batchReqVO) {
        // 1. 校验门店 ID
        validateStoreIdRequired(batchReqVO.getStoreId());

        // 2. 校验批量数据不能为空
        if (CollUtil.isEmpty(batchReqVO.getBuildList())) {
            throw exception(BUILD_CREATE_FAILED);
        }

        // 3. 逐条校验并插入
        for (BuildBatchItemReqVO item : batchReqVO.getBuildList()) {
            if (item == null || StrUtil.isBlank(item.getName())) {
                throw exception(BUILD_CREATE_FAILED);
            }

            // 同一个门店下，楼栋名称不能重复
            validateBuildNameUnique(batchReqVO.getStoreId(), item.getName(), null);

            BuildDO build = BeanUtils.toBean(item, BuildDO.class);
            build.setStoreId(batchReqVO.getStoreId());
            build.setCode(null);
            build.setBitNumber(resolveBuildBitNumberForCreate(batchReqVO.getStoreId(), item.getBitNumber()));

            insertBuildWithGeneratedCode(build);
        }
    }

    /**
     * 修改楼栋
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateBuild(BuildSaveReqVO updateReqVO) {
        // 1. 校验 ID
        if (updateReqVO.getId() == null) {
            throw exception(BUILD_NOT_EXISTS);
        }

        // 2. 校验门店 ID
        validateStoreIdRequired(updateReqVO.getStoreId());

        // 3. 校验楼栋存在，并且必须属于当前门店
        BuildDO oldBuild = validateBuildExists(updateReqVO.getId(), updateReqVO.getStoreId());

        // 4. 校验楼栋名称是否重复
        String name = StrUtil.isNotBlank(updateReqVO.getName()) ? updateReqVO.getName() : oldBuild.getName();
        validateBuildNameUnique(updateReqVO.getStoreId(), name, updateReqVO.getId());

        // 5. 转换更新对象。唯一编码创建后不可修改。
        BuildDO updateObj = BeanUtils.toBean(updateReqVO, BuildDO.class);
        updateObj.setCode(null);
        updateObj.setBitNumber(resolveBuildBitNumberForUpdate(
                updateReqVO.getStoreId(),
                updateReqVO.getBitNumber(),
                oldBuild.getBitNumber(),
                oldBuild.getId()
        ));

        /*
         * 重要：
         * 修改楼栋时，不建议更新 store_id 字段本身。
         * store_id 只作为 WHERE 条件，防止跨门店修改。
         *
         * 否则 SQL 会出现：
         * SET store_id = ?
         *
         * 更推荐：
         * WHERE id = ? AND store_id = ?
         */
        updateObj.setStoreId(null);

        // 6. 根据 id + storeId 修改
        int update = buildMapper.updateByIdAndStoreId(updateObj, updateReqVO.getStoreId());
        if (update <= 0) {
            throw exception(BUILD_UPDATE_FAILED);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteBuild(Long id, Long storeId) {
        // 1. 校验楼栋 ID
        if (id == null) {
            throw exception(BUILD_NOT_EXISTS);
        }

        // 2. 校验门店 ID
        validateStoreIdRequired(storeId);

        // 3. 校验楼栋存在，并且该楼栋必须属于当前门店
        validateBuildExists(id, storeId);

        // 4. 校验当前门店下是否存在关联楼层
        validateBuildCanDelete(id, storeId);

        // 5. 根据 id + storeId 删除楼栋
        int delete = buildMapper.deleteByIdAndStoreId(id, storeId);

        log.info("[删除楼栋][执行删除结果][id={}, storeId={}, deleteRows={}]", id, storeId, delete);

        if (delete <= 0) {
            throw exception(BUILD_DELETE_FAILED);
        }
    }

    /**
     * 批量删除楼栋
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteBuildListByIds(List<Long> ids, Long storeId) {
        // 1. 校验门店 ID
        validateStoreIdRequired(storeId);

        // 2. 校验 ids
        if (CollUtil.isEmpty(ids)) {
            throw exception(BUILD_BATCH_DELETE_FAILED);
        }

        // 3. 校验楼栋是否都存在，并且都属于当前门店
        validateBuildExists(ids, storeId);

        // 4. 校验是否有关联楼层
        validateBuildCanDelete(ids);

        // 5. 根据 ids + storeId 批量删除
        int delete = buildMapper.deleteByIdsAndStoreId(ids, storeId);

        /*
         * 这里用去重后的数量校验，避免前端传重复 ID 导致误判。
         */
        int expectedSize = new HashSet<>(ids).size();
        if (delete != expectedSize) {
            throw exception(BUILD_BATCH_DELETE_FAILED);
        }
    }

    /**
     * 获得楼栋详情
     */
    @Override
    public BuildDO getBuild(Long id, Long storeId) {
        validateStoreIdRequired(storeId);
        return validateBuildExists(id, storeId);
    }

    /**
     * 获得楼栋分页
     */
    @Override
    public PageResult<BuildDO> getBuildPage(BuildPageReqVO pageReqVO) {
        validateStoreIdRequired(pageReqVO.getStoreId());
        return buildMapper.selectPage(pageReqVO);
    }

    /**
     * 获得当前门店楼栋列表
     */
    @Override
    public List<BuildDO> getBuildList(Long storeId) {
        validateStoreIdRequired(storeId);
        return buildMapper.selectListByStoreId(storeId);
    }

    /**
     * 为楼栋生成固定 6 位十进制唯一编码并插入。
     *
     * <p>不能只做“先查后插”，因为并发请求可能同时查到不存在。
     * 正确做法是：随机生成候选值 + 数据库唯一索引 + 碰撞重试。</p>
     */
    private void insertBuildWithGeneratedCode(BuildDO build) {
        for (int retry = 1; retry <= CODE_GENERATE_MAX_RETRY; retry++) {
            build.setId(null);
            build.setCode(HotelUniqueCodeUtils.generateThreeByteDecimalCode());

            try {
                int insertCount = buildMapper.insert(build);
                if (insertCount <= 0 || build.getId() == null) {
                    throw exception(BUILD_CREATE_FAILED);
                }

                log.info("[楼栋唯一编码][生成成功][buildId={}, storeId={}, code={}, retry={}]",
                        build.getId(), build.getStoreId(), build.getCode(), retry);
                return;
            } catch (DuplicateKeyException ex) {
                if (!HotelUniqueCodeUtils.isDuplicateForIndex(ex, BUILD_CODE_UNIQUE_INDEX)) {
                    throw ex;
                }

                log.warn("[楼栋唯一编码][发生碰撞，准备重试][storeId={}, code={}, retry={}]",
                        build.getStoreId(), build.getCode(), retry);
            }
        }

        throw exception(BUILD_CODE_GENERATE_FAILED);
    }

    /**
     * 校验门店 ID 必传
     */
    private void validateStoreIdRequired(Long storeId) {
        if (storeId == null) {
            throw exception(BUILD_STORE_ID_REQUIRED);
        }
        if (storeId <= 0 || !userStoreService.hasStorePermission(storeId)) {
            throw exception(SELF_IOT_STORE_FORBIDDEN);
        }
    }

    /**
     * 根据 id + storeId 校验楼栋是否存在
     */
    private BuildDO validateBuildExists(Long id, Long storeId) {
        if (id == null) {
            throw exception(BUILD_NOT_EXISTS);
        }

        BuildDO build = buildMapper.selectByIdAndStoreId(id, storeId);
        if (build == null) {
            throw exception(BUILD_NOT_EXISTS);
        }

        return build;
    }

    /**
     * 批量校验楼栋是否都存在，并且都属于当前门店
     */
    private void validateBuildExists(List<Long> ids, Long storeId) {
        if (CollUtil.isEmpty(ids)) {
            throw exception(BUILD_BATCH_DELETE_FAILED);
        }

        Set<Long> idSet = new HashSet<>(ids);
        List<BuildDO> buildList = buildMapper.selectListByIdsAndStoreId(idSet, storeId);

        if (CollUtil.isEmpty(buildList) || buildList.size() != idSet.size()) {
            throw exception(BUILD_NOT_EXISTS);
        }
    }

    /**
     * 校验楼栋名称是否重复
     *
     * 规则：
     * 同一个门店下，楼栋名称不能重复。
     *
     * @param storeId 门店 ID
     * @param name 楼栋名称
     * @param id 当前楼栋 ID，新增时为 null，修改时为自身 ID
     */
    private void validateBuildNameUnique(Long storeId, String name, Long id) {
        validateStoreIdRequired(storeId);

        if (StrUtil.isBlank(name)) {
            return;
        }

        BuildDO build = buildMapper.selectByStoreIdAndName(storeId, name);
        if (build == null) {
            return;
        }

        // 修改时查到的是自己，不算重复
        if (id != null && ObjUtil.equal(build.getId(), id)) {
            return;
        }

        throw exception(BUILD_NAME_EXISTS);
    }


    /**
     * 解析并规范化楼栋协议映射编号。
     *
     * 重点：h_build.bit_number 不是 h_build.code，也不是楼栋名称里的数字；
     * 它只表示门锁协议里的楼栋角标序号，只允许 01~08。
     */
    private String normalizeProtocolBuildBitNumber(String rawBitNumber) {
        try {
            return ProtocolBitNumberUtils.normalizeOrdinal(rawBitNumber, ProtocolBitNumberUtils.MAX_BUILD_BIT_NUMBER);
        } catch (com.nexloko.lkl.framework.common.exception.ServiceException | IllegalArgumentException ex) {
            throw exception(BUILD_BIT_NUMBER_RANGE_ERROR);
        }
    }

    private String safeNormalizeExistingProtocolBuildBitNumber(String rawBitNumber, Long buildId) {
        if (StrUtil.isBlank(rawBitNumber)) {
            return null;
        }
        try {
            return normalizeProtocolBuildBitNumber(rawBitNumber);
        } catch (RuntimeException ex) {
            log.warn("【楼栋映射编号】发现历史非法数据，已跳过并等待重新分配：buildId={}, bitNumber={}", buildId, rawBitNumber);
            return null;
        }
    }

    private String resolveBuildBitNumberForCreate(Long storeId, String reqBitNumber) {
        String bitNumber = normalizeProtocolBuildBitNumber(reqBitNumber);
        if (StrUtil.isBlank(bitNumber)) {
            bitNumber = nextAvailableBuildBitNumber(storeId, null);
        }
        validateBuildBitNumberUnique(storeId, bitNumber, null);
        return bitNumber;
    }

    private String resolveBuildBitNumberForUpdate(Long storeId, String reqBitNumber, String oldBitNumber, Long excludeId) {
        String bitNumber = normalizeProtocolBuildBitNumber(reqBitNumber);

        // 修改楼栋名称/描述时，如果前端留空，优先保留旧的合法映射编号，避免已下发门锁的 A2-06 失配。
        if (StrUtil.isBlank(bitNumber)) {
            bitNumber = safeNormalizeExistingProtocolBuildBitNumber(oldBitNumber, excludeId);
        }
        if (StrUtil.isBlank(bitNumber)) {
            bitNumber = nextAvailableBuildBitNumber(storeId, excludeId);
        }

        validateBuildBitNumberUnique(storeId, bitNumber, excludeId);
        return bitNumber;
    }

    private String nextAvailableBuildBitNumber(Long storeId, Long excludeId) {
        Set<Integer> used = loadUsedBuildBitNumbers(storeId, excludeId);
        for (int i = 1; i <= ProtocolBitNumberUtils.MAX_BUILD_BIT_NUMBER; i++) {
            if (!used.contains(i)) {
                return String.format(java.util.Locale.ROOT, "%02d", i);
            }
        }
        throw exception(BUILD_BIT_NUMBER_NOT_AVAILABLE);
    }

    private Set<Integer> loadUsedBuildBitNumbers(Long storeId, Long excludeId) {
        List<BuildDO> builds = buildMapper.selectListByStoreId(storeId);
        Set<Integer> used = new LinkedHashSet<>();
        if (CollUtil.isEmpty(builds)) {
            return used;
        }
        for (BuildDO build : builds) {
            if (build == null || Objects.equals(build.getId(), excludeId)) {
                continue;
            }
            String normalized = safeNormalizeExistingProtocolBuildBitNumber(build.getBitNumber(), build.getId());
            if (StrUtil.isBlank(normalized)) {
                continue;
            }
            used.add(Integer.parseInt(normalized));
        }
        return used;
    }

    private void validateBuildBitNumberUnique(Long storeId, String bitNumber, Long excludeId) {
        if (StrUtil.isBlank(bitNumber)) {
            throw exception(BUILD_BIT_NUMBER_RANGE_ERROR);
        }
        List<BuildDO> builds = buildMapper.selectListByStoreId(storeId);
        if (CollUtil.isEmpty(builds)) {
            return;
        }
        for (BuildDO build : builds) {
            if (build == null || Objects.equals(build.getId(), excludeId)) {
                continue;
            }
            String existsBitNumber = safeNormalizeExistingProtocolBuildBitNumber(build.getBitNumber(), build.getId());
            if (bitNumber.equals(existsBitNumber)) {
                throw exception(BUILD_BIT_NUMBER_DUPLICATE);
            }
        }
    }

    /**
     * 校验单个楼栋是否允许删除
     */
    private void validateBuildCanDelete(Long id) {
        Long count = floorMapper.selectCountByBuildId(id);
        if (count != null && count > 0) {
            throw exception(BUILD_HAS_RELATED_FLOOR);
        }
    }

    /**
     * 校验批量楼栋是否允许删除
     */
    private void validateBuildCanDelete(List<Long> ids) {
        Long count = floorMapper.selectCountByBuildIds(ids);
        if (count != null && count > 0) {
            throw exception(BUILD_HAS_RELATED_FLOOR);
        }
    }

    /**
     * 校验单个楼栋是否允许删除
     *
     * 重点：
     * 1. 必须同时使用 storeId + buildId；
     * 2. 不能只根据 buildId 判断；
     * 3. 避免跨门店关联校验不严谨；
     * 4. 打印 count，方便确认当前楼栋下是否还有楼层。
     *
     * @param buildId 楼栋 ID
     * @param storeId 门店 ID
     */
    private void validateBuildCanDelete(Long buildId, Long storeId) {
        if (buildId == null) {
            throw exception(BUILD_NOT_EXISTS);
        }

        if (storeId == null) {
            throw exception(STORE_ID_REQUIRED);
        }

        Long count = floorMapper.selectCountByStoreIdAndBuildId(storeId, buildId);

        log.info(
                "[删除楼栋][楼层引用检查][storeId={}, buildId={}, floorCount={}]",
                storeId,
                buildId,
                count
        );

        if (count != null && count > 0) {
            log.warn(
                    "[删除楼栋][禁止删除，当前楼栋下存在关联楼层][storeId={}, buildId={}, floorCount={}]",
                    storeId,
                    buildId,
                    count
            );
            throw exception(BUILD_HAS_RELATED_FLOOR);
        }
    }


    /**
     * 校验批量楼栋是否允许删除
     *
     * 重点：
     * 1. 批量删除也必须带 storeId；
     * 2. 只允许校验当前门店下的楼层关联；
     * 3. 防止批量删除时跨门店判断不严谨。
     *
     * @param buildIds 楼栋 ID 集合
     * @param storeId 门店 ID
     */
    private void validateBuildCanDelete(List<Long> buildIds, Long storeId) {
        if (CollUtil.isEmpty(buildIds)) {
            return;
        }

        if (storeId == null) {
            throw exception(STORE_ID_REQUIRED);
        }

        Long count = floorMapper.selectCountByStoreIdAndBuildIds(storeId, buildIds);

        if (count != null && count > 0) {
            throw exception(BUILD_HAS_RELATED_FLOOR);
        }
    }

}