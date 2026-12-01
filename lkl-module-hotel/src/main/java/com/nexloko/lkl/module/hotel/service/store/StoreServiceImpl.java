package com.nexloko.lkl.module.hotel.service.store;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.nexloko.lkl.framework.common.enums.CommonStatusEnum;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.nexloko.lkl.module.hotel.controller.admin.store.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.build.BuildDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.brand.BrandDO;
import com.nexloko.lkl.module.hotel.dal.mysql.build.BuildMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.brand.BrandMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.userstore.UserStoreMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.storeproduct.StoreProductMapper;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;
import com.nexloko.lkl.module.hotel.service.sectorpassword.CardSectorPasswordService;
import com.nexloko.lkl.module.hotel.util.CardWriteConfigUtil;
import com.nexloko.lkl.module.hotel.util.LockUtil2;
import com.nexloko.lkl.module.system.controller.admin.dept.vo.dept.DeptSaveReqVO;
import com.nexloko.lkl.module.system.dal.dataobject.dept.DeptDO;
import com.nexloko.lkl.module.system.dal.dataobject.user.AdminUserDO;
import com.nexloko.lkl.module.system.dal.mysql.user.AdminUserMapper;
import com.nexloko.lkl.module.system.service.dept.DeptService;
import com.nexloko.lkl.module.system.service.permission.PermissionService;
import com.nexloko.lkl.module.system.service.user.UserAdministrationScope;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.util.*;
import java.util.stream.Collectors;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.*;

/**
 * 门店 Service 实现类
 *
 * 关闭多租户后的核心规则：
 *
 * 1. 不再从 TenantContextHolder 获取 tenantId；
 * 2. 不再根据 tenantId 查询 h_store；
 * 3. 超级管理员可以访问全部门店；
 * 4. 普通员工只能访问 system_user_store 授权的门店；
 * 5. 所有门店判断都以 h_store.id 为准；
 * 6. system_user_store.id 不能当成 storeId 使用。
 */
@Slf4j
@Service
@Validated
public class StoreServiceImpl implements StoreService {

    @Resource
    private StoreMapper storeMapper;

    @Resource
    private CardSectorPasswordService cardSectorPasswordService;

    @Resource
    private BrandMapper brandMapper;

    @Resource
    private BuildMapper buildMapper;

    @Resource
    private UserStoreMapper userStoreMapper;

    @Resource
    private StoreProductMapper storeProductMapper;

    /**
     * 用户门店权限统一服务。
     *
     * <p>平台角色判断、普通用户门店授权判断必须全部从这里进入，
     * 禁止在本类再次通过配置用户 ID 或自行枚举角色进行判断。</p>
     */
    @Resource
    private UserStoreService userStoreService;

    @Resource @org.springframework.context.annotation.Lazy
    private UserAdministrationScope administrationScope;

    @Resource
    private DeptService deptService;

    @Resource
    private AdminUserMapper adminUserMapper;

    @Resource
    private PermissionService permissionService;

    /**
     * 门店同步到 system_dept 时的父部门 ID。
     *
     * 默认挂在根部门下面。如果后续希望把所有门店挂在“门店管理”这个部门下面，
     * 可以在配置文件增加：
     *
     * hotel:
     *   store-dept-parent-id: 123
     */
    @Value("${hotel.store-dept-parent-id:0}")
    private Long storeDeptParentId;

    /**
     * system_dept.name 当前数据库长度是 varchar(30)。
     *
     * h_store.name 虽然是 varchar(50)，但是为了做到两个表 name 完全同步，
     * 创建 / 修改门店时统一限制为 30 个字符。
     */
    private static final int SYSTEM_DEPT_NAME_MAX_LENGTH = 30;

    /** 酒店图片张数限制默认值：未配置时默认允许 3 张。 */
    private static final int DEFAULT_HOTEL_IMAGE_LIMIT = 3;

    /** 酒店图片张数限制最大值：避免误配置过大导致小程序首页加载过慢。 */
    private static final int MAX_HOTEL_IMAGE_LIMIT = 20;

    private static final String BASE_ID_TYPE_GENERAL = "GENERAL";
    private static final String BASE_ID_TYPE_CUSTOMER = "CUSTOMER";
    private static final String BASE_ID_TYPE_FLOOR = "FLOOR";
    private static final String BASE_ID_TYPE_BUILD = "BUILD";

    /** 门店写卡配置允许操作的角色：超级管理员。 */
    private static final String STORE_CARD_CONFIG_ROLE_SUPER_ADMIN = "super_admin";

    /** 门店写卡配置允许操作的角色：平台管理员。 */
    private static final String STORE_CARD_CONFIG_ROLE_PLATFORM_ADMIN = "platform_admin";

    /** 门店写卡配置允许操作的角色：平台员工。 */
    private static final String STORE_CARD_CONFIG_ROLE_PLATFORM_STAFF = "platform_staff";

    /**
     * 关联校验必须在服务端执行，不能仅依赖前端必填。
     *
     * @param allowDisabled 仅用于编辑时继续保留自身已关联的停用品牌
     */
    private void validateStoreBrand(Integer brandId, boolean allowDisabled) {
        if (brandId == null) {
            throw exception(STORE_BRAND_REQUIRED);
        }
        BrandDO brand = brandMapper.selectById(brandId);
        if (brand == null) {
            throw exception(STORE_BRAND_NOT_EXISTS);
        }
        if (!allowDisabled && !CommonStatusEnum.ENABLE.getStatus().equals(brand.getStatus())) {
            throw exception(STORE_BRAND_DISABLED);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createStore(StoreSaveReqVO createReqVO) {
        // 双重校验：除了接口 hotel:store:create 权限，必须为启用的超管或平台管理员。
        // 防止其他角色误配创建权限，产生无法访问/无授权的新门店。
        if (!administrationScope.isSuperAdministrator()
                && !administrationScope.isStoreScopedPlatformAdministrator()) {
            throw exception(USER_ADMINISTRATION_SCOPE_FORBIDDEN);
        }
        validateStoreBrand(createReqVO.getBrandId(), false);
        normalizeAndValidateStoreName(createReqVO);
        normalizeAndValidateHotelImageLimit(createReqVO);
        prepareCardWriteConfigForCreate(createReqVO);
        validateStoreNameUnique(createReqVO.getName(), null);

        buildStoreAddress(createReqVO);

        StoreDO store = BeanUtils.toBean(createReqVO, StoreDO.class);

        // 随机生成门店标识
        store.setCode(LockUtil2.getStoreId());

        int insertCount = storeMapper.insert(store);
        if (insertCount <= 0 || store.getId() == null) {
            throw exception(STORE_CREATE_FAILED);
        }

        /*
         * 创建门店后，同步创建 system_dept，并把部门 ID 回写到 h_store.dept_id。
         *
         * 这样可以做到：
         * 1. h_store.name 与 system_dept.name 一一同步；
         * 2. 用户管理页面选择部门时，实际选择的就是门店；
         * 3. 后续可以按部门树实现分店铺用户管理。
         */
        Long deptId = createDeptForStore(store);
        if (storeMapper.updateDeptId(store.getId(), deptId) <= 0) {
            throw exception(STORE_DEPT_SYNC_FAILED);
        }

        // 必须在创建事务中写入：平台管理员第一次建店也能立即看到自己的门店。
        // 不能调用 assignUserStores：该接口是全量替换授权，且禁止操作人给自己改权限。
        userStoreService.grantCreatedStoreToCreator(store.getId());

        log.info("[createStore][门店、部门与创建人授权已原子保存，storeId={}, storeName={}, deptId={}]",
                store.getId(), store.getName(), deptId);
        return store.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateStore(StoreSaveReqVO updateReqVO) {
        validateCurrentUserCanAccessStore(updateReqVO.getId());
        StoreDO oldStore = cardSectorPasswordService.lockStore(updateReqVO.getId());
        cardSectorPasswordService.validateStorePasswordChange(oldStore, updateReqVO.getCardSectorPwd(),
                updateReqVO.getExpectedCardSectorPwd());
        // 已关联的停用品牌允许继续保留；不允许改为其它停用品牌。
        boolean unchangedBrand = Objects.equals(oldStore.getBrandId(), updateReqVO.getBrandId());
        validateStoreBrand(updateReqVO.getBrandId(), unchangedBrand);

        normalizeAndValidateStoreName(updateReqVO);
        normalizeAndValidateHotelImageLimit(updateReqVO);
        prepareCardWriteConfigForUpdate(updateReqVO, oldStore);
        validateStoreNameUnique(updateReqVO.getName(), updateReqVO.getId());

        buildStoreAddress(updateReqVO);

        StoreDO updateObj = BeanUtils.toBean(updateReqVO, StoreDO.class);
        // 改密时保留旧密码：新旧不同才写 preCardSectorPwd，未改则保持原值
        cardSectorPasswordService.applyPrePasswordIfChanged(oldStore, updateObj, updateObj.getCardSectorPwd());

        int updateCount = storeMapper.updateById(updateObj);
        if (updateCount <= 0) {
            throw exception(STORE_UPDATE_FAILED);
        }

        cardSectorPasswordService.synchronizeStorePassword(oldStore,
                updateObj.getCardSectorPwd() == null ? CardWriteConfigUtil.resolveCardSectorPwd(oldStore)
                        : updateObj.getCardSectorPwd(),
                updateObj.getCardSector(), "STORE_CONFIG", null);
        syncDeptForUpdatedStore(oldStore, updateObj);

        log.info("[updateStore][门店修改成功并同步部门，storeId={}, storeName={}, oldDeptId={}]",
                updateObj.getId(), updateObj.getName(), oldStore.getDeptId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteStore(Long id) {
        StoreDO store = validateStoreExists(id);
        validateCurrentUserCanAccessStore(id);

        validateStoreNotRelatedBuild(id, store.getName());
        validateStoreDeptNotRelatedUser(store.getDeptId(), store.getName());

        int deleteCount = storeMapper.deleteById(id);
        if (deleteCount <= 0) {
            throw exception(STORE_DELETE_FAILED);
        }

        userStoreMapper.deletePhysicalByStoreIds(Collections.singletonList(id));
        // 同步清理门店的硬件产品分配关系（中间表）
        storeProductMapper.deletePhysicalByStoreId(id);
        deleteStoreDeptIfNecessary(store);

        log.info("[deleteStore][门店删除成功并同步删除部门，storeId={}, storeName={}, deptId={}]",
                store.getId(), store.getName(), store.getDeptId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteStoreListByIds(List<Long> ids) {
        if (CollUtil.isEmpty(ids)) {
            return;
        }

        // Validate the entire request before deleting any store or its related records.
        for (Long id : ids) {
            validateCurrentUserCanAccessStore(id);
        }

        List<StoreDO> storeList = storeMapper.selectBatchIds(ids);
        if (CollUtil.isEmpty(storeList)) {
            throw exception(STORE_NOT_EXISTS);
        }

        validateStoreListNotRelatedBuild(ids);
        validateStoreDeptListNotRelatedUser(storeList);

        int deleteCount = storeMapper.deleteByIds(ids);
        if (deleteCount <= 0) {
            throw exception(STORE_BATCH_DELETE_FAILED);
        }

        userStoreMapper.deletePhysicalByStoreIds(ids);
        // 同步清理批量删除门店的硬件产品分配关系（中间表）
        storeProductMapper.deletePhysicalByStoreIds(ids);
        for (StoreDO store : storeList) {
            deleteStoreDeptIfNecessary(store);
        }

        log.info("[deleteStoreListByIds][批量删除门店成功并同步删除部门，storeIds={}]", ids);
    }

    @Override
    public StoreDO getStore(Long id) {
        validateCurrentUserCanAccessStore(id);
        return validateStoreExists(id);
    }

    @Override
    public PageResult<StoreDO> getStorePage(StorePageReqVO pageReqVO) {
        List<Long> visibleStoreIds = getCurrentUserVisibleStoreIds();

        /*
         * visibleStoreIds == null：
         * 平台超级管理员，不追加门店 ID 限制。
         *
         * visibleStoreIds 为空集合：
         * 普通员工没有任何门店授权，直接返回空分页。
         *
         * visibleStoreIds 非空：
         * 普通员工只能查询授权门店。
         */
        if (visibleStoreIds != null && CollUtil.isEmpty(visibleStoreIds)) {
            log.info("[getStorePage][当前用户没有任何授权门店，返回空分页][userId={}]",
                    SecurityFrameworkUtils.getLoginUserId());
            return new PageResult<>(Collections.emptyList(), 0L);
        }

        return storeMapper.selectPage(pageReqVO, visibleStoreIds);
    }

    @Override
    public List<StoreDO> getStoreList() {
        List<Long> visibleStoreIds = getCurrentUserVisibleStoreIds();

        if (visibleStoreIds != null && CollUtil.isEmpty(visibleStoreIds)) {
            log.info("[getStoreList][当前用户没有任何授权门店，返回空列表][userId={}]",
                    SecurityFrameworkUtils.getLoginUserId());
            return Collections.emptyList();
        }

        if (visibleStoreIds == null) {
            return storeMapper.selectList(
                    new LambdaQueryWrapper<StoreDO>()
                            .orderByDesc(StoreDO::getId)
            );
        }

        return storeMapper.selectList(
                new LambdaQueryWrapper<StoreDO>()
                        .in(StoreDO::getId, visibleStoreIds)
                        .orderByDesc(StoreDO::getId)
        );
    }

    @Override
    public StoreBasicInfoRespVO getStoreBasicInfo(Long storeId) {
        StoreDO store;

        /*
         * 情况一：
         * 前端传了 storeId。
         *
         * 关闭多租户后：
         * 1. 先校验门店是否存在；
         * 2. 再校验当前登录用户是否有权限访问该门店；
         * 3. 不再使用 tenantId。
         */
        if (storeId != null) {
            validateCurrentUserCanAccessStore(storeId);
            store = storeMapper.selectByIdAndDeletedFalse(storeId);
        } else {
            /*
             * 情况二：
             * 前端没有传 storeId。
             *
             * 平台超级管理员：
             * 取系统最新门店。
             *
             * 普通员工：
             * 取自己授权门店里最新的一条。
             */
            List<Long> visibleStoreIds = getCurrentUserVisibleStoreIds();

            if (visibleStoreIds != null && CollUtil.isEmpty(visibleStoreIds)) {
                throw exception(STORE_NOT_EXISTS);
            }

            if (visibleStoreIds == null) {
                store = storeMapper.selectLatest();
            } else {
                store = storeMapper.selectLatestByIds(visibleStoreIds);
            }
        }

        if (store == null) {
            throw exception(STORE_NOT_EXISTS);
        }

        return buildStoreBasicInfoRespVO(store);
    }

    @Override
    public List<Long> getCurrentUserVisibleStoreIds() {
        Long userId = SecurityFrameworkUtils.getLoginUserId();

        log.info("[getCurrentUserVisibleStoreIds][开始获取当前用户可见门店][userId={}]", userId);

        if (userId == null) {
            log.warn("[getCurrentUserVisibleStoreIds][当前登录用户ID为空]");
            return Collections.emptyList();
        }

        /*
         * 平台层角色：
         * 返回 null 表示不追加 store_id IN 条件。
         *
         * 这里必须按角色判断，不能再按配置中的用户 ID 判断。
         * 否则通过“角色管理”新分配的 platform_admin 账号不会被识别，
         * 最终会错误地去查询 system_user_store，导致门店列表为空。
         */
        if (userStoreService.isPlatformRoleUser(userId)
                && !administrationScope.isStoreScopedPlatformOperator()) {
            log.info("[getCurrentUserVisibleStoreIds][当前用户是平台层角色，可访问全部门店][userId={}]", userId);
            return null;
        }

        /*
         * 普通员工：
         * 只查询 system_user_store 授权表。
         *
         * 注意：
         * 这里不再拼 tenant_id。
         */
        List<Long> storeIds = userStoreService.getAuthorizedStoreIds(userId);

        if (CollUtil.isEmpty(storeIds)) {
            log.warn("[getCurrentUserVisibleStoreIds][普通员工没有授权门店][userId={}]", userId);
            return Collections.emptyList();
        }

        log.info("[getCurrentUserVisibleStoreIds][普通员工授权门店ID][userId={}, storeIds={}]",
                userId, storeIds);

        return storeIds;
    }

    @Override
    public List<StoreSimpleRespVO> getVisitStoreSimpleList() {
        /*
         * 这个方法如果旧页面还在调用，也要保持可用。
         *
         * 关闭多租户后：
         * 直接复用 getStoreList() 的权限逻辑：
         *
         * 1. 平台超级管理员：全部门店；
         * 2. 普通员工：授权门店；
         * 3. 无授权：空列表。
         */
        List<StoreDO> stores = getStoreList();

        log.info("[getVisitStoreSimpleList][最终返回门店][userId={}, storeSize={}]",
                SecurityFrameworkUtils.getLoginUserId(),
                stores == null ? 0 : stores.size());

        if (CollUtil.isEmpty(stores)) {
            return Collections.emptyList();
        }

        return stores.stream()
                .map(this::convertToSimpleRespVO)
                .collect(Collectors.toList());
    }


    @Override
    public StoreCardConfigRespVO getStoreCardConfig(Long storeId, String cardNumber) {
        StoreDO store = validateStoreExists(storeId);
        validateCurrentUserCanAccessStore(storeId);
        StoreCardConfigRespVO config = buildStoreCardConfigRespVO(store);
        if (cardNumber != null) {
            // 保留本次查询的门店默认密码，再填入该卡各扇区的认证密码。
            config.setStoreSectorPwd(config.getCardSectorPwd());
            int sector = config.getCardSector();
            config.setCardSectorPwd(cardSectorPasswordService.resolveAppliedPassword(store, cardNumber, sector));
            if (sector < 15) {
                config.setLogSectorPwd(cardSectorPasswordService.resolveAppliedPassword(store, cardNumber, sector + 1));
            }
        }
        return config;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateStoreCardConfig(StoreCardConfigSaveReqVO reqVO) {
        if (reqVO == null || reqVO.getStoreId() == null) {
            throw exception(STORE_ID_REQUIRED);
        }

        //assertCanManageStoreCardConfig();

        validateCurrentUserCanAccessStore(reqVO.getStoreId());
        StoreDO store = cardSectorPasswordService.lockStore(reqVO.getStoreId());
        cardSectorPasswordService.validateStorePasswordChange(store, reqVO.getCardSectorPwd(),
                reqVO.getExpectedCardSectorPwd());
        String requestedPassword = reqVO.getCardSectorPwd() == null
                ? CardWriteConfigUtil.resolveCardSectorPwd(store) : reqVO.getCardSectorPwd();

        StoreDO updateObj = new StoreDO();
        updateObj.setId(store.getId());
        updateObj.setCardSector(CardWriteConfigUtil.normalizeCardSector(reqVO.getCardSector()));
        updateObj.setCardSectorPwd(CardWriteConfigUtil.normalizeSectorPwd(requestedPassword));
        updateObj.setBaseIdGeneral(normalizeOrGenerateBaseId(reqVO.getBaseIdGeneral(), store.getBaseIdGeneral()));
        updateObj.setBaseIdCustomer(normalizeOrGenerateBaseId(reqVO.getBaseIdCustomer(), store.getBaseIdCustomer()));
        updateObj.setBaseIdFloor(normalizeOrGenerateBaseId(reqVO.getBaseIdFloor(), store.getBaseIdFloor()));
        updateObj.setBaseIdBuild(normalizeOrGenerateBaseId(reqVO.getBaseIdBuild(), store.getBaseIdBuild()));
        // 改密时保留旧密码：新旧不同才写 preCardSectorPwd，未改则保持原值
        cardSectorPasswordService.applyPrePasswordIfChanged(store, updateObj, reqVO.getCardSectorPwd());

        int rows = storeMapper.updateById(updateObj);
        if (rows <= 0) {
            throw exception(STORE_UPDATE_FAILED);
        }

        cardSectorPasswordService.synchronizeStorePassword(store, updateObj.getCardSectorPwd(),
                updateObj.getCardSector(), "STORE_CARD_CONFIG", null);

        log.info("[updateStoreCardConfig][门店写卡配置更新成功 storeId={}, cardSector={}, baseIdGeneral={}, baseIdCustomer={}, baseIdFloor={}, baseIdBuild={}]",
                store.getId(), updateObj.getCardSector(), updateObj.getBaseIdGeneral(), updateObj.getBaseIdCustomer(),
                updateObj.getBaseIdFloor(), updateObj.getBaseIdBuild());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public StoreBaseIdGenerateRespVO generateStoreBaseId(StoreBaseIdGenerateReqVO reqVO) {
        if (reqVO == null) {
            throw exception(STORE_CARD_CONFIG_BASE_ID_TYPE_INVALID);
        }

       // assertCanManageStoreCardConfig();

        String type = normalizeBaseIdType(reqVO.getBaseIdType());
        String baseId = CardWriteConfigUtil.generateBaseId();
        Long storeId = reqVO.getStoreId();

        /*
         * 新增门店时还没有 storeId：
         * 仍然必须走后台生成，返回给前端填入表单，等“确定”新增门店时一起保存。
         * 这一步不回写数据库，因为门店还不存在。
         */
        if (storeId == null) {
            StoreBaseIdGenerateRespVO respVO = new StoreBaseIdGenerateRespVO();
            respVO.setStoreId(null);
            respVO.setBaseIdType(type);
            respVO.setBaseId(baseId);
            log.info("[generateStoreBaseId][新增门店场景，仅后台生成不回写 type={}, baseId={}]", type, baseId);
            return respVO;
        }

        StoreDO store = validateStoreExists(storeId);
        validateCurrentUserCanAccessStore(storeId);

        int rows;
        switch (type) {
            case BASE_ID_TYPE_GENERAL:
                rows = storeMapper.updateBaseIdGeneral(store.getId(), baseId);
                break;
            case BASE_ID_TYPE_CUSTOMER:
                rows = storeMapper.updateBaseIdCustomer(store.getId(), baseId);
                break;
            case BASE_ID_TYPE_FLOOR:
                rows = storeMapper.updateBaseIdFloor(store.getId(), baseId);
                break;
            case BASE_ID_TYPE_BUILD:
                rows = storeMapper.updateBaseIdBuild(store.getId(), baseId);
                break;
            default:
                throw exception(STORE_CARD_CONFIG_BASE_ID_TYPE_INVALID);
        }

        if (rows <= 0) {
            throw exception(CARD_RECORD_BASE_ID_UPDATE_FAILED);
        }

        StoreBaseIdGenerateRespVO respVO = new StoreBaseIdGenerateRespVO();
        respVO.setStoreId(store.getId());
        respVO.setBaseIdType(type);
        respVO.setBaseId(baseId);

        log.info("[generateStoreBaseId][编辑门店场景，后台生成并回写成功 storeId={}, type={}, baseId={}]", store.getId(), type, baseId);
        return respVO;
    }

    /**
     * 校验门店是否存在。
     */
    private StoreDO validateStoreExists(Long id) {
        if (id == null) {
            throw exception(STORE_NOT_EXISTS);
        }

        StoreDO storeDO = storeMapper.selectByIdAndDeletedFalse(id);
        if (storeDO == null) {
            throw exception(STORE_NOT_EXISTS);
        }

        return storeDO;
    }

    /**
     * 校验当前登录用户是否可以访问指定门店。
     *
     * 关闭多租户后：
     * 1. 先判断 h_store 是否存在；
     * 2. 平台超级管理员直接放行；
     * 3. 普通员工必须在 system_user_store 有 user_id + store_id 授权关系。
     */
    public void validateCurrentUserCanAccessStore(Long storeId) {
        if (storeId == null) {
            throw exception(STORE_NOT_EXISTS);
        }

        StoreDO store = storeMapper.selectByIdAndDeletedFalse(storeId);
        if (store == null) {
            throw exception(STORE_NOT_EXISTS);
        }

        Long loginUserId = SecurityFrameworkUtils.getLoginUserId();
        if (loginUserId == null) {
            throw exception(STORE_NOT_EXISTS);
        }

        if (!userStoreService.hasStorePermission(storeId)) {
            log.warn("[validateCurrentUserCanAccessStore][当前用户没有该门店访问权限][userId={}, storeId={}]",
                    loginUserId, storeId);
            throw exception(STORE_NOT_EXISTS);
        }
    }

    /**
     * 统一处理门店名称。
     *
     * 重点说明：
     * 1. h_store.name 数据库字段是 varchar(50)；
     * 2. system_dept.name 数据库字段是 varchar(30)；
     * 3. 现在要求创建门店时同步创建部门，并且两个 name 一一对应；
     * 4. 所以后端统一把门店名称限制为 30 个字符，避免 h_store 能保存但 system_dept 保存失败。
     */
    private void normalizeAndValidateStoreName(StoreSaveReqVO reqVO) {
        if (reqVO == null || StrUtil.isBlank(reqVO.getName())) {
            return;
        }

        String storeName = StrUtil.trim(reqVO.getName());
        reqVO.setName(storeName);

        if (storeName.length() > SYSTEM_DEPT_NAME_MAX_LENGTH) {
            throw exception(
                    STORE_NAME_TOO_LONG_FOR_DEPT.getCode(),
                    "门店名称【" + storeName + "】长度为 " + storeName.length()
                            + " 个字符，不能超过 " + SYSTEM_DEPT_NAME_MAX_LENGTH
                            + " 个字符，因为需要同步到系统部门名称"
            );
        }
    }

    /**
     * 统一处理酒店图片上传张数限制。
     *
     * <p>规则：
     * 1. 新增门店未配置时默认 3 张；
     * 2. 修改门店时如果前端不传，则不主动覆盖历史值；
     * 3. 配置范围控制在 1~20 张，避免首页轮播加载过多图片。
     * </p>
     */
    private void normalizeAndValidateHotelImageLimit(StoreSaveReqVO reqVO) {
        if (reqVO == null) {
            return;
        }

        Integer limit = reqVO.getHotelImageLimit();
        if (limit == null) {
            if (reqVO.getId() == null) {
                reqVO.setHotelImageLimit(DEFAULT_HOTEL_IMAGE_LIMIT);
            }
            return;
        }

        if (limit < 1 || limit > MAX_HOTEL_IMAGE_LIMIT) {
            throw exception(
                    STORE_IMAGE_LIMIT_INVALID.getCode(),
                    "酒店图片上传张数限制必须在 1 到 " + MAX_HOTEL_IMAGE_LIMIT + " 张之间"
            );
        }
    }

    /**
     * 创建门店对应的系统部门。
     *
     * 一一对应规则：
     * 1. 先创建 h_store，拿到 storeId；
     * 2. 再创建 system_dept，拿到 deptId；
     * 3. 最后把 deptId 回写到 h_store.dept_id；
     * 4. 后续后台用户的 system_users.dept_id 指向这个部门，就可以按门店维度归属用户。
     */
    private Long createDeptForStore(StoreDO store) {
        if (store == null || store.getId() == null) {
            throw exception(STORE_DEPT_SYNC_FAILED);
        }

        DeptSaveReqVO deptSaveReqVO = buildDeptSaveReqVO(store, null);
        try {
            return deptService.createDept(deptSaveReqVO);
        } catch (RuntimeException ex) {
            log.error("[createDeptForStore][门店同步创建部门失败，storeId={}, storeName={}]",
                    store.getId(), store.getName(), ex);
            throw ex;
        }
    }

    /**
     * 修改门店时同步 system_dept。
     *
     * 兼容历史数据：
     * 1. 如果旧门店已经有 deptId，则更新对应部门；
     * 2. 如果旧门店没有 deptId，说明是历史数据或迁移前数据，则补建部门并回写 dept_id；
     * 3. 如果 deptId 指向的部门不存在，也重新补建，避免脏数据导致用户无法归属门店。
     */
    private void syncDeptForUpdatedStore(StoreDO oldStore, StoreDO updateStore) {
        if (oldStore == null || updateStore == null || oldStore.getId() == null) {
            return;
        }

        StoreDO latestStore = storeMapper.selectById(oldStore.getId());
        if (latestStore == null) {
            return;
        }

        Long deptId = oldStore.getDeptId();
        DeptDO oldDept = deptId == null ? null : deptService.getDept(deptId);

        if (deptId == null || oldDept == null) {
            Long newDeptId = createDeptForStore(latestStore);
            storeMapper.updateDeptId(latestStore.getId(), newDeptId);
            latestStore.setDeptId(newDeptId);
            log.info("[syncDeptForUpdatedStore][历史门店补建部门成功，storeId={}, deptId={}]",
                    latestStore.getId(), newDeptId);
            return;
        }

        DeptSaveReqVO deptSaveReqVO = buildDeptSaveReqVO(latestStore, oldDept);
        try {
            deptService.updateDept(deptSaveReqVO);
        } catch (RuntimeException ex) {
            log.error("[syncDeptForUpdatedStore][门店同步更新部门失败，storeId={}, deptId={}, storeName={}]",
                    latestStore.getId(), deptId, latestStore.getName(), ex);
            throw ex;
        }
    }

    /**
     * 构建部门保存对象。
     *
     * 部门字段映射：
     * - system_dept.name      = h_store.name
     * - system_dept.parent_id = 配置 hotel.store-dept-parent-id，默认 0
     * - system_dept.sort      = h_store.id，便于按照创建顺序展示
     * - system_dept.status    = h_store.status，保持启用/停用一致
     */
    private DeptSaveReqVO buildDeptSaveReqVO(StoreDO store, DeptDO oldDept) {
        DeptSaveReqVO deptSaveReqVO = new DeptSaveReqVO();

        if (oldDept != null) {
            deptSaveReqVO.setId(oldDept.getId());
            deptSaveReqVO.setParentId(oldDept.getParentId());
            deptSaveReqVO.setSort(oldDept.getSort());
            deptSaveReqVO.setLeaderUserId(oldDept.getLeaderUserId());
            deptSaveReqVO.setPhone(oldDept.getPhone());
            deptSaveReqVO.setEmail(oldDept.getEmail());
        } else {
            deptSaveReqVO.setParentId(storeDeptParentId == null ? DeptDO.PARENT_ID_ROOT : storeDeptParentId);
            deptSaveReqVO.setSort(buildDeptSort(store.getId()));
            deptSaveReqVO.setPhone(store.getContactPhone());
            deptSaveReqVO.setEmail(store.getEmail());
        }

        deptSaveReqVO.setName(store.getName());
        deptSaveReqVO.setStatus(normalizeCommonStatus(store.getStatus()));

        if (deptSaveReqVO.getParentId() == null) {
            deptSaveReqVO.setParentId(DeptDO.PARENT_ID_ROOT);
        }
        if (deptSaveReqVO.getSort() == null) {
            deptSaveReqVO.setSort(buildDeptSort(store.getId()));
        }

        return deptSaveReqVO;
    }

    /**
     * 门店状态转换成部门状态。
     *
     * 当前项目 CommonStatusEnum：
     * - 0 = 启用
     * - 1 = 停用
     */
    private Integer normalizeCommonStatus(Integer status) {
        if (CommonStatusEnum.DISABLE.getStatus().equals(status)) {
            return CommonStatusEnum.DISABLE.getStatus();
        }
        return CommonStatusEnum.ENABLE.getStatus();
    }

    /**
     * 部门排序字段是 Integer，门店 ID 是 Long，这里做安全转换。
     */
    private Integer buildDeptSort(Long storeId) {
        if (storeId == null) {
            return 0;
        }
        if (storeId > Integer.MAX_VALUE) {
            return Integer.MAX_VALUE;
        }
        return storeId.intValue();
    }

    /**
     * 删除门店时同步删除对应部门。
     */
    private void deleteStoreDeptIfNecessary(StoreDO store) {
        if (store == null || store.getDeptId() == null) {
            return;
        }

        DeptDO dept = deptService.getDept(store.getDeptId());
        if (dept == null) {
            return;
        }

        deptService.deleteDept(store.getDeptId());
    }

    /**
     * 删除单个门店前，校验该门店对应部门下是否还有用户。
     *
     * 规则：
     * 如果 system_users.dept_id 还指向该门店部门，说明这个门店还在管理用户，不能直接删除。
     */
    private void validateStoreDeptNotRelatedUser(Long deptId, String storeName) {
        if (deptId == null) {
            return;
        }

        Long count = adminUserMapper.selectCount(new LambdaQueryWrapper<AdminUserDO>()
                .eq(AdminUserDO::getDeptId, deptId));

        if (count != null && count > 0) {
            throw exception(
                    STORE_HAS_RELATED_USER.getCode(),
                    "门店【" + storeName + "】对应部门下已有 " + count
                            + " 个后台用户，不能删除，请先把这些用户调整到其它门店部门或删除用户后再操作"
            );
        }
    }

    /**
     * 批量删除门店前，校验这些门店对应部门下是否还有用户。
     */
    private void validateStoreDeptListNotRelatedUser(List<StoreDO> storeList) {
        if (CollUtil.isEmpty(storeList)) {
            return;
        }

        List<Long> deptIds = storeList.stream()
                .map(StoreDO::getDeptId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());

        if (CollUtil.isEmpty(deptIds)) {
            return;
        }

        List<AdminUserDO> userList = adminUserMapper.selectList(new LambdaQueryWrapper<AdminUserDO>()
                .select(AdminUserDO::getDeptId)
                .in(AdminUserDO::getDeptId, deptIds));

        if (CollUtil.isEmpty(userList)) {
            return;
        }

        Set<Long> relatedDeptIds = userList.stream()
                .map(AdminUserDO::getDeptId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        if (CollUtil.isEmpty(relatedDeptIds)) {
            return;
        }

        String storeNames = storeList.stream()
                .filter(store -> relatedDeptIds.contains(store.getDeptId()))
                .map(StoreDO::getName)
                .filter(StrUtil::isNotBlank)
                .collect(Collectors.joining("、"));

        throw exception(
                STORE_HAS_RELATED_USER.getCode(),
                "门店【" + storeNames + "】对应部门下已有后台用户，不能删除，请先把这些用户调整到其它门店部门或删除用户后再操作"
        );
    }

    /**
     * 校验门店名称是否唯一。
     *
     * 关闭多租户后：
     * 门店名称按全局唯一处理。
     */
    private void validateStoreNameUnique(String name, Long excludeId) {
        if (StrUtil.isBlank(name)) {
            return;
        }

        StoreDO storeDO = storeMapper.selectOne(
                Wrappers.<StoreDO>lambdaQuery()
                        .eq(StoreDO::getName, name.trim())
                        .ne(excludeId != null, StoreDO::getId, excludeId)
                        .last("LIMIT 1")
        );

        if (storeDO != null) {
            throw exception(
                    STORE_NAME_EXISTS.getCode(),
                    "门店名称【" + name + "】已存在，请勿重复添加"
            );
        }
    }

    /**
     * 校验门店是否已绑定楼栋。
     */
    private void validateStoreNotRelatedBuild(Long storeId, String storeName) {
        Long count = buildMapper.selectCount(
                Wrappers.<BuildDO>lambdaQuery()
                        .eq(BuildDO::getStoreId, storeId)
        );

        if (count != null && count > 0) {
            throw exception(
                    STORE_HAS_RELATED_BUILD.getCode(),
                    "门店【" + storeName + "】下已绑定 " + count + " 个楼栋，不能删除，请先解除楼栋关联后再删除"
            );
        }
    }

    /**
     * 批量删除前校验门店是否已绑定楼栋。
     */
    private void validateStoreListNotRelatedBuild(List<Long> storeIds) {
        if (CollUtil.isEmpty(storeIds)) {
            return;
        }

        List<BuildDO> relatedBuildList = buildMapper.selectList(
                Wrappers.<BuildDO>lambdaQuery()
                        .select(BuildDO::getStoreId)
                        .in(BuildDO::getStoreId, storeIds)
        );

        if (CollUtil.isEmpty(relatedBuildList)) {
            return;
        }

        Set<Long> relatedStoreIds = relatedBuildList.stream()
                .map(BuildDO::getStoreId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        if (CollUtil.isEmpty(relatedStoreIds)) {
            return;
        }

        List<StoreDO> storeList = storeMapper.selectBatchIds(relatedStoreIds);

        Map<Long, String> storeNameMap = storeList.stream()
                .collect(Collectors.toMap(StoreDO::getId, StoreDO::getName, (a, b) -> a));

        String storeNames = relatedStoreIds.stream()
                .map(id -> storeNameMap.getOrDefault(id, String.valueOf(id)))
                .collect(Collectors.joining("、"));

        throw exception(
                STORE_HAS_RELATED_BUILD.getCode(),
                "门店【" + storeNames + "】已绑定楼栋，不能删除，请先解除楼栋关联后再删除"
        );
    }

    /**
     * 当前登录用户是否可以维护门店写卡配置。
     *
     * 允许：super_admin、platform_admin、platform_staff。
     * 禁止：store_manager、store_admin、store_staff 等门店层角色。
     */
    private boolean canManageStoreCardConfig() {
        Long userId = SecurityFrameworkUtils.getLoginUserId();
        if (userId == null) {
            return false;
        }
        return permissionService.hasAnyRoles(userId,
                STORE_CARD_CONFIG_ROLE_SUPER_ADMIN,
                STORE_CARD_CONFIG_ROLE_PLATFORM_ADMIN,
                STORE_CARD_CONFIG_ROLE_PLATFORM_STAFF);
    }

    /**
     * 写卡配置操作权限断言。
     */
    private void assertCanManageStoreCardConfig() {
        if (canManageStoreCardConfig()) {
            return;
        }
        Long userId = SecurityFrameworkUtils.getLoginUserId();
        log.warn("[assertCanManageStoreCardConfig][当前账号无门店写卡配置权限 userId={}]", userId);
        throw exception(STORE_CARD_CONFIG_PERMISSION_DENIED);
    }

    /**
     * 新增门店时处理写卡配置。
     *
     * 有权限角色：保存前端传入的后台生成值或手工输入值；
     * 无权限角色：不接受抓包传入的写卡配置，只保存系统默认扇区和默认密码。
     */
    private void prepareCardWriteConfigForCreate(StoreSaveReqVO reqVO) {
        if (canManageStoreCardConfig()) {
            normalizeAndValidateCardWriteConfig(reqVO, true);
            return;
        }

        reqVO.setCardSector(CardWriteConfigUtil.DEFAULT_CARD_SECTOR);
        reqVO.setCardSectorPwd(CardWriteConfigUtil.DEFAULT_CARD_SECTOR_PWD);
        reqVO.setBaseIdGeneral(null);
        reqVO.setBaseIdCustomer(null);
        reqVO.setBaseIdFloor(null);
        reqVO.setBaseIdBuild(null);
    }

    /**
     * 修改门店时处理写卡配置。
     *
     * 有权限角色：允许修改；
     * 无权限角色：保留数据库旧值，防止隐藏字段或抓包修改写卡配置。
     */
    private void prepareCardWriteConfigForUpdate(StoreSaveReqVO reqVO, StoreDO oldStore) {
        if (canManageStoreCardConfig()) {
            normalizeAndValidateCardWriteConfig(reqVO, false);
            return;
        }

        reqVO.setCardSector(oldStore.getCardSector());
        reqVO.setCardSectorPwd(oldStore.getCardSectorPwd());
        reqVO.setBaseIdGeneral(oldStore.getBaseIdGeneral());
        reqVO.setBaseIdCustomer(oldStore.getBaseIdCustomer());
        reqVO.setBaseIdFloor(oldStore.getBaseIdFloor());
        reqVO.setBaseIdBuild(oldStore.getBaseIdBuild());
    }

    /**
     * 规范化 baseId 类型。
     */
    private String normalizeBaseIdType(String baseIdType) {
        String type = StrUtil.trimToEmpty(baseIdType).toUpperCase();
        switch (type) {
            case BASE_ID_TYPE_GENERAL:
            case BASE_ID_TYPE_CUSTOMER:
            case BASE_ID_TYPE_FLOOR:
            case BASE_ID_TYPE_BUILD:
                return type;
            default:
                throw exception(STORE_CARD_CONFIG_BASE_ID_TYPE_INVALID);
        }
    }

    /**
     * 统一处理门店写卡配置。
     *
     * 创建门店：前端不传时使用历史默认值，保证老门店可直接制卡；
     * 修改门店：前端传什么就以后端规则清洗后保存，制卡端只读取后台配置。
     */
    private void normalizeAndValidateCardWriteConfig(StoreSaveReqVO reqVO, boolean create) {
        if (reqVO == null) {
            return;
        }

        if (create || reqVO.getCardSector() != null) {
            reqVO.setCardSector(CardWriteConfigUtil.normalizeCardSector(reqVO.getCardSector()));
        }
        if (create || StrUtil.isNotBlank(reqVO.getCardSectorPwd())) {
            reqVO.setCardSectorPwd(CardWriteConfigUtil.normalizeSectorPwd(reqVO.getCardSectorPwd()));
        }

        String baseIdGeneral =
                CardWriteConfigUtil.normalizeBaseId(reqVO.getBaseIdGeneral());

        reqVO.setBaseIdGeneral(baseIdGeneral);
        reqVO.setBaseIdCustomer(CardWriteConfigUtil.normalizeBaseId(reqVO.getBaseIdCustomer()));
        reqVO.setBaseIdFloor(CardWriteConfigUtil.normalizeBaseId(reqVO.getBaseIdFloor()));

        /*
         * 酒店规则：
         * 通卡基准ID与楼栋基准ID必须一致。
         * 防止前端、接口调用、历史版本造成两个ID不一致。
         */
        reqVO.setBaseIdBuild(baseIdGeneral);
    }

    /**
     * 构建门店写卡配置响应。
     */
    private StoreCardConfigRespVO buildStoreCardConfigRespVO(StoreDO store) {
        StoreCardConfigRespVO respVO = new StoreCardConfigRespVO();
        respVO.setStoreId(store.getId());
        respVO.setCardSector(CardWriteConfigUtil.resolveCardSector(store));
        respVO.setCardSectorPwd(CardWriteConfigUtil.resolveCardSectorPwd(store));
        respVO.setBaseIdGeneral(normalizeBaseIdSilently(store.getBaseIdGeneral()));
        respVO.setBaseIdCustomer(normalizeBaseIdSilently(store.getBaseIdCustomer()));
        respVO.setBaseIdFloor(normalizeBaseIdSilently(store.getBaseIdFloor()));
        respVO.setBaseIdBuild(normalizeBaseIdSilently(store.getBaseIdBuild()));
        return respVO;
    }

    /**
     * 保存写卡配置时：用户填写则按用户值保存；用户留空则优先保留已有合法值；已有值也为空/非法时自动生成。
     */
    private String normalizeOrGenerateBaseId(String newValue, String oldValue) {
        String input = normalizeBaseIdSilently(newValue);
        if (StrUtil.isNotBlank(input)) {
            return input;
        }
        String old = normalizeBaseIdSilently(oldValue);
        if (StrUtil.isNotBlank(old)) {
            return old;
        }
        return CardWriteConfigUtil.generateBaseId();
    }

    private String normalizeBaseIdSilently(String value) {
        try {
            return CardWriteConfigUtil.normalizeBaseId(value);
        } catch (com.nexloko.lkl.framework.common.exception.ServiceException | IllegalArgumentException ex) {
            return null;
        }
    }

    /**
     * 构建门店基本信息响应。
     */
    private StoreBasicInfoRespVO buildStoreBasicInfoRespVO(StoreDO store) {
        StoreBasicInfoRespVO respVO = new StoreBasicInfoRespVO();

        respVO.setId(store.getId());
        respVO.setBrandId(store.getBrandId());
        respVO.setName(store.getName());
        respVO.setDeptId(store.getDeptId());
        respVO.setCode(store.getCode());
        respVO.setAddress(store.getAddress());
        respVO.setProvince(store.getProvince());
        respVO.setCity(store.getCity());
        respVO.setEmail(store.getEmail());
        respVO.setStarLevel(store.getStarLevel());
        respVO.setHotelType(store.getHotelType());
        respVO.setRoomCount(store.getRoomCount());
        respVO.setOpenDate(store.getOpenDate());
        respVO.setStatus(store.getStatus());

        respVO.setLogoUrl(store.getLogoUrl());
        respVO.setHotelImageLimit(store.getHotelImageLimit());
        respVO.setContactPhone(store.getContactPhone());
        respVO.setContactPerson(store.getContactPerson());
        respVO.setCustomerPhone(store.getCustomerPhone());
        respVO.setDescription(store.getDescription());
        respVO.setWifiName(store.getWifiName());
        respVO.setWifiPWD(store.getWifiPWD());
        respVO.setRemark(store.getRemark());
        respVO.setCardSector(store.getCardSector());
        respVO.setCardSectorPwd(store.getCardSectorPwd());
        respVO.setBaseIdGeneral(store.getBaseIdGeneral());
        respVO.setBaseIdCustomer(store.getBaseIdCustomer());
        respVO.setBaseIdFloor(store.getBaseIdFloor());
        respVO.setBaseIdBuild(store.getBaseIdBuild());
        respVO.setCreateTime(store.getCreateTime());
        respVO.setUpdateTime(store.getUpdateTime());
        respVO.setProvinceCode(store.getProvinceCode());
        respVO.setProvinceName(store.getProvinceName());
        respVO.setCityCode(store.getCityCode());
        respVO.setCityName(store.getCityName());
        respVO.setDistrictCode(store.getDistrictCode());
        respVO.setDistrictName(store.getDistrictName());
        respVO.setFullAddress(store.getFullAddress());

        return respVO;
    }

    /**
     * 转门店简单 VO。
     */
    private StoreSimpleRespVO convertToSimpleRespVO(StoreDO store) {
        StoreSimpleRespVO vo = new StoreSimpleRespVO();

        vo.setId(store.getId());
        vo.setName(store.getName());

        return vo;
    }

    /**
     * 构建门店地址字段。
     */
    private void buildStoreAddress(StoreSaveReqVO reqVO) {
        if (reqVO == null) {
            return;
        }

        if (StrUtil.isBlank(reqVO.getProvince()) && StrUtil.isNotBlank(reqVO.getProvinceName())) {
            reqVO.setProvince(reqVO.getProvinceName());
        }

        if (StrUtil.isBlank(reqVO.getCity()) && StrUtil.isNotBlank(reqVO.getCityName())) {
            reqVO.setCity(reqVO.getCityName());
        }

        String provinceName = StrUtil.blankToDefault(reqVO.getProvinceName(), "");
        String cityName = StrUtil.blankToDefault(reqVO.getCityName(), "");
        String districtName = StrUtil.blankToDefault(reqVO.getDistrictName(), "");
        String address = StrUtil.blankToDefault(reqVO.getAddress(), "");

        String fullAddress = provinceName + cityName + districtName + address;

        if (StrUtil.isNotBlank(fullAddress)) {
            reqVO.setFullAddress(fullAddress);
        }
    }

}
