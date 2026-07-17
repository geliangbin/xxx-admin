package com.nexloko.lkl.module.hotel.service.version;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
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
        // 1. 规范化入参：默认文件类型、去空格、文件名兜底、状态兜底
        normalizeSaveReqVO(createReqVO, null);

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

        // 2. 校验数据存在，并拿到旧数据用于固定外部下载地址
        VersionDO oldVersion = validateVersionExists(updateReqVO.getId());

        // 3. 规范化入参。重要：旧 url 一旦存在，修改版本时不允许替换成新 url，只允许覆盖旧 url 背后的文件内容。
        normalizeSaveReqVO(updateReqVO, oldVersion);

        // 4. 校验版本唯一性（排除自己）
        validateVersionUnique(updateReqVO);

        // 5. 别名允许重复，不再单独校验别名唯一

        // 6. 更新。version.url 会保持为原下载地址，避免已经对外提供的下载地址失效。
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
     * 规范化新增/修改参数。
     *
     * <p>这里不改变表结构，只做兼容增强：</p>
     * <ul>
     *     <li>文件类型为空时默认智能门锁固件包；</li>
     *     <li>文本字段统一 trim，避免前后空格导致重复校验失真；</li>
     *     <li>修改时旧 url 已存在，则 url 固定保持旧值；</li>
     *     <li>修改时没有重新上传/替换文件，保留旧 original/fileSize；</li>
     *     <li>修改时重新替换了文件，允许更新 original/fileSize 展示，但不改变 url；</li>
     *     <li>新增时如果 original 没传，则从下载地址中提取文件名；</li>
     *     <li>状态为空时默认开启。</li>
     * </ul>
     */
    private void normalizeSaveReqVO(VersionSaveReqVO reqVO, VersionDO oldVersion) {
        fillDefaultFileType(reqVO);

        reqVO.setAlias(trimToNull(reqVO.getAlias()));
        reqVO.setProtocol(trimToNull(reqVO.getProtocol()));
        reqVO.setDeviceModel(trimToNull(reqVO.getDeviceModel()));
        reqVO.setVersion(trimToNull(reqVO.getVersion()));
        reqVO.setFileSize(trimToNull(reqVO.getFileSize()));
        reqVO.setUrl(trimToNull(reqVO.getUrl()));
        reqVO.setOriginal(trimToNull(reqVO.getOriginal()));
        reqVO.setRemark(trimToNull(reqVO.getRemark()));

        if (oldVersion != null) {
            boolean oldUrlExists = StrUtil.isNotBlank(oldVersion.getUrl());
            boolean requestUrlBlank = StrUtil.isBlank(reqVO.getUrl());
            boolean requestUrlChanged = StrUtil.isNotBlank(reqVO.getUrl())
                    && !ObjUtil.equal(reqVO.getUrl(), oldVersion.getUrl());

            // 核心规则：旧下载地址一旦存在，修改/替换文件都不能改变 version.url。
            if (oldUrlExists) {
                reqVO.setUrl(oldVersion.getUrl());
            } else if (requestUrlBlank) {
                reqVO.setUrl(oldVersion.getUrl());
            }

            // 文件名：传了新文件名就更新展示；没传则保留旧值；旧值也没有时再从 url 兜底提取。
            if (StrUtil.isBlank(reqVO.getOriginal())) {
                reqVO.setOriginal(StrUtil.isNotBlank(oldVersion.getOriginal())
                        ? oldVersion.getOriginal()
                        : extractFileNameFromUrl(reqVO.getUrl()));
            }

            // 文件大小：替换文件时前端会传新大小；没传则保留旧大小。
            if (StrUtil.isBlank(reqVO.getFileSize())) {
                reqVO.setFileSize(oldVersion.getFileSize());
            }

            // 兼容旧前端误传新 url 的情况：这里不会改变 DB url，但保留 original/fileSize 的更新。
            if (requestUrlChanged && oldUrlExists) {
                reqVO.setUrl(oldVersion.getUrl());
            }
        }

        if (StrUtil.isBlank(reqVO.getOriginal()) && StrUtil.isNotBlank(reqVO.getUrl())) {
            reqVO.setOriginal(extractFileNameFromUrl(reqVO.getUrl()));
        }
        if (reqVO.getStatus() == null) {
            reqVO.setStatus(1);
        }
    }

    private String trimToNull(String value) {
        if (StrUtil.isBlank(value)) {
            return null;
        }
        return StrUtil.trim(value);
    }



    private String extractFileNameFromUrl(String url) {
        if (StrUtil.isBlank(url)) {
            return null;
        }
        String cleanUrl = url;
        int queryIndex = cleanUrl.indexOf('?');
        if (queryIndex >= 0) {
            cleanUrl = cleanUrl.substring(0, queryIndex);
        }
        int slashIndex = cleanUrl.lastIndexOf('/');
        if (slashIndex >= 0 && slashIndex + 1 < cleanUrl.length()) {
            return cleanUrl.substring(slashIndex + 1);
        }
        return cleanUrl;
    }

    /**
     * 校验版本是否存在
     *
     * @param id 主键ID
     */
    private VersionDO validateVersionExists(Long id) {
        VersionDO version = versionMapper.selectById(id);
        if (version == null) {
            throw exception(VERSION_NOT_EXISTS);
        }
        return version;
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
