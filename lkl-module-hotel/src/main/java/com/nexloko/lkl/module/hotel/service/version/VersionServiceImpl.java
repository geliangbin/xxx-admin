package com.nexloko.lkl.module.hotel.service.version;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.ObjUtil;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.module.hotel.controller.admin.version.vo.VersionPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.version.vo.VersionSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.version.VersionDO;
import com.nexloko.lkl.module.hotel.dal.mysql.version.VersionMapper;
import com.nexloko.lkl.module.hotel.enums.version.VersionFileTypeEnum;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.util.List;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.VERSION_DUPLICATE;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.VERSION_ID_REQUIRED;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.VERSION_IDS_REQUIRED;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.VERSION_NOT_EXISTS;

/**
 * 版本升级 Service 实现类
 *
 * @author jack
 */
@Service
@Validated
public class VersionServiceImpl implements VersionService {

    @Resource
    private VersionMapper versionMapper;

    @Override
    public Long createVersion(VersionSaveReqVO createReqVO) {
        // 1. 文件类型没有传时，默认按“智能门锁固件包”保存
        fillDefaultFileType(createReqVO);

        // 2. 校验版本唯一性：文件类型 + 硬件型号 + 协议版本 + 固件版本
        validateVersionUnique(createReqVO);

        // 3. 别名允许重复，不再单独校验别名唯一

        // 4. 转换并插入
        VersionDO version = BeanUtils.toBean(createReqVO, VersionDO.class);
        versionMapper.insert(version);

        // 5. 返回主键
        return version.getId();
    }

    @Override
    public void updateVersion(VersionSaveReqVO updateReqVO) {
        // 1. 参数校验
        if (updateReqVO.getId() == null) {
            throw exception(VERSION_ID_REQUIRED);
        }

        // 2. 文件类型没有传时，默认按“智能门锁固件包”保存
        fillDefaultFileType(updateReqVO);

        // 3. 校验数据存在
        validateVersionExists(updateReqVO.getId());

        // 4. 校验版本唯一性（排除自己）
        validateVersionUnique(updateReqVO);

        // 5. 别名允许重复，不再单独校验别名唯一

        // 6. 更新
        VersionDO updateObj = BeanUtils.toBean(updateReqVO, VersionDO.class);
        versionMapper.updateById(updateObj);
    }

    @Override
    public void deleteVersion(Long id) {
        // 1. 参数校验
        if (id == null) {
            throw exception(VERSION_ID_REQUIRED);
        }

        // 2. 校验存在
        validateVersionExists(id);

        // 3. 删除
        versionMapper.deleteById(id);
    }

    @Override
    public void deleteVersionListByIds(List<Long> ids) {
        // 1. 参数校验
        if (CollUtil.isEmpty(ids)) {
            throw exception(VERSION_IDS_REQUIRED);
        }

        // 2. 逐个校验存在（防止前端传不存在的ID）
        for (Long id : ids) {
            validateVersionExists(id);
        }

        // 3. 批量删除
        versionMapper.deleteByIds(ids);
    }

    /**
     * 填充默认文件类型。
     *
     * <p>历史数据和旧前端可能没有 fileType 字段，为了兼容旧调用，统一默认成：
     * 1=智能门锁固件包。</p>
     */
    private void fillDefaultFileType(VersionSaveReqVO reqVO) {
        if (reqVO.getFileType() == null) {
            reqVO.setFileType(VersionFileTypeEnum.DEFAULT_TYPE);
        }
    }

    /**
     * 校验版本是否存在
     *
     * @param id 主键ID
     */
    private void validateVersionExists(Long id) {
        if (versionMapper.selectById(id) == null) {
            throw exception(VERSION_NOT_EXISTS);
        }
    }

    /**
     * 校验版本唯一性
     *
     * 唯一规则：
     * 同一 fileType + deviceModel + protocol + version 不能重复
     *
     * @param reqVO 请求参数
     */
    private void validateVersionUnique(VersionSaveReqVO reqVO) {
        VersionDO dbVersion = versionMapper.selectByUniqueCondition(
                reqVO.getFileType(),
                reqVO.getDeviceModel(),
                reqVO.getProtocol(),
                reqVO.getVersion()
        );

        if (dbVersion == null) {
            return;
        }

        // 新增时：查到了就是重复
        if (reqVO.getId() == null) {
            throw exception(VERSION_DUPLICATE);
        }

        // 修改时：查到的不是自己，才算重复
        if (!ObjUtil.equal(dbVersion.getId(), reqVO.getId())) {
            throw exception(VERSION_DUPLICATE);
        }
    }

    @Override
    public VersionDO getVersion(Long id) {
        return versionMapper.selectById(id);
    }

    @Override
    public PageResult<VersionDO> getVersionPage(VersionPageReqVO pageReqVO) {
        return versionMapper.selectPage(pageReqVO);
    }

    @Override
    public List<VersionDO> getEnabledVersionListByDeviceModel(String deviceModel) {
        return versionMapper.selectEnabledListByDeviceModel(deviceModel);
    }

}