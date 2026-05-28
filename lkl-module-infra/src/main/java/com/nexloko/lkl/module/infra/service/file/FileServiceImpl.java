//package com.nexloko.lkl.module.infra.service.file;
//
//import cn.hutool.core.date.LocalDateTimeUtil;
//import cn.hutool.core.io.FileUtil;
//import cn.hutool.core.lang.Assert;
//import cn.hutool.core.util.RandomUtil;
//import cn.hutool.core.util.StrUtil;
//import cn.hutool.crypto.digest.DigestUtil;
//import com.google.common.annotations.VisibleForTesting;
//import com.nexloko.lkl.framework.common.pojo.PageResult;
//import com.nexloko.lkl.framework.common.util.http.HttpUtils;
//import com.nexloko.lkl.framework.common.util.object.BeanUtils;
//import com.nexloko.lkl.framework.tenant.core.context.TenantContextHolder; // 这里按你项目实际包名改
//import com.nexloko.lkl.module.infra.controller.admin.file.vo.file.FileCreateReqVO;
//import com.nexloko.lkl.module.infra.controller.admin.file.vo.file.FilePageReqVO;
//import com.nexloko.lkl.module.infra.controller.admin.file.vo.file.FilePresignedUrlRespVO;
//import com.nexloko.lkl.module.infra.dal.dataobject.file.FileDO;
//import com.nexloko.lkl.module.infra.dal.mysql.file.FileMapper;
//import com.nexloko.lkl.module.infra.framework.file.core.client.FileClient;
//import com.nexloko.lkl.module.infra.framework.file.core.client.FileClientFactory;
//import com.nexloko.lkl.module.infra.framework.file.core.utils.FileTypeUtils;
//import lombok.RequiredArgsConstructor;
//import lombok.SneakyThrows;
//import org.springframework.stereotype.Service;
//
//import java.time.LocalDateTime;
//import java.util.List;
//
//import static com.nexloko.lkl.module.infra.enums.ErrorCodeConstants.FILE_NOT_EXISTS;
//
//@Service
//@RequiredArgsConstructor
//public class FileServiceImpl implements FileService {
//
//    private final FileClientFactory fileClientFactory;
//    private final FileMapper fileMapper;
//
//    @Override
//    public PageResult<FileDO> getFilePage(FilePageReqVO pageReqVO) {
//        return fileMapper.selectPage(pageReqVO);
//    }
//
//    @Override
//    @SneakyThrows
//    public String createFile(byte[] content, String name, String type) {
//        // 1. 推断 MIME 类型
//        if (StrUtil.isBlank(type)) {
//            type = FileTypeUtils.getMineType(content, name);
//        }
//
//        // 2. 推断文件名
//        if (StrUtil.isBlank(name)) {
//            name = DigestUtil.sha256Hex(content);
//        }
//
//        // 3. 自动补后缀
//        if (StrUtil.isBlank(FileUtil.extName(name))) {
//            String extension = FileTypeUtils.getExtension(type);
//            if (StrUtil.isNotBlank(extension)) {
//                name = name + extension;
//            }
//        }
//
//        // 4. 生成固定业务上传路径：store/{tenantId}/{yyyy}/{MM}/{dd}/{filename}
//        String path = generateUploadPath(name);
//
//        // 5. 获取主客户端
//        FileClient client = fileClientFactory.getMasterFileClient();
//        Assert.notNull(client, "主文件客户端不能为空");
//
//        // 6. 上传
//        String url = client.upload(content, path, type);
//
//        // 7. 落库
//        fileMapper.insert(new FileDO()
//                .setClientCode(client.getClientCode())
//                .setName(name)
//                .setPath(path)
//                .setUrl(url)
//                .setType(type)
//                .setSize((long) content.length));
//
//        return url;
//    }
//
//    @Override
//    @SneakyThrows
//    public FilePresignedUrlRespVO presignPutUrl(String name) {
//        String path = generateUploadPath(name);
//
//        FileClient client = fileClientFactory.getMasterFileClient();
//        Assert.notNull(client, "主文件客户端不能为空");
//
//        String uploadUrl = client.presignPutUrl(path);
//        String visitUrl = client.presignGetUrl(path, null);
//
//        return new FilePresignedUrlRespVO()
//                .setClientCode(client.getClientCode())
//                .setPath(path)
//                .setUploadUrl(uploadUrl)
//                .setUrl(visitUrl);
//    }
//
//    @Override
//    public Long createFile(FileCreateReqVO createReqVO) {
//        createReqVO.setUrl(HttpUtils.removeUrlQuery(createReqVO.getUrl()));
//
//        // 校验客户端存在
//        fileClientFactory.getFileClient(createReqVO.getClientCode());
//
//        FileDO file = BeanUtils.toBean(createReqVO, FileDO.class);
//        fileMapper.insert(file);
//        return file.getId();
//    }
//
//    @Override
//    public FileDO getFile(Long id) {
//        return validateFileExists(id);
//    }
//
//    @Override
//    @SneakyThrows
//    public void deleteFile(Long id) {
//        FileDO file = validateFileExists(id);
//
//        FileClient client = fileClientFactory.getFileClient(file.getClientCode());
//        Assert.notNull(client, "文件客户端不能为空: " + file.getClientCode());
//
//        client.delete(file.getPath());
//        fileMapper.deleteById(id);
//    }
//
//    @Override
//    @SneakyThrows
//    public void deleteFileList(List<Long> ids) {
//        List<FileDO> files = fileMapper.selectByIds(ids);
//        for (FileDO file : files) {
//            FileClient client = fileClientFactory.getFileClient(file.getClientCode());
//            Assert.notNull(client, "文件客户端不能为空: " + file.getClientCode());
//            client.delete(file.getPath());
//        }
//        fileMapper.deleteByIds(ids);
//    }
//
//    @Override
//    public byte[] getFileContent(String clientCode, String path) throws Exception {
//        FileClient client = fileClientFactory.getFileClient(clientCode);
//        Assert.notNull(client, "文件客户端不能为空: " + clientCode);
//        return client.getContent(path);
//    }
//
//    /**
//     * 生成固定业务上传路径
//     *
//     * 规则：
//     * store/{tenantId}/{yyyy}/{MM}/{dd}/{mainName}_{yyyyMMddHHmmss}A{3位随机数}.{ext}
//     *
//     * 示例：
//     * store/26/2026/03/14/3_20260314195055A002.jpg
//     */
//    @VisibleForTesting
//    String generateUploadPath(String originalName) {
//        Long tenantId = TenantContextHolder.getTenantId();
//        if (tenantId == null) {
//            tenantId = 0L;
//        }
//
//        LocalDateTime now = LocalDateTime.now();
//
//        // 日期目录：2026/03/14
//        String dateDir = LocalDateTimeUtil.format(now, "yyyy/MM/dd");
//
//        // 文件主名
//        String mainName = FileUtil.mainName(originalName);
//        if (StrUtil.isBlank(mainName)) {
//            mainName = "file";
//        }
//
//        // 只保留中文、字母、数字、下划线、中划线
//        mainName = mainName.replaceAll("[^\\u4e00-\\u9fa5a-zA-Z0-9_-]", "");
//        if (StrUtil.isBlank(mainName)) {
//            mainName = "file";
//        }
//
//        // 后缀
//        String ext = FileUtil.extName(originalName);
//
//        // 时间部分：20260314195055
//        String timePart = LocalDateTimeUtil.format(now, "yyyyMMddHHmmss");
//
//        // 3位随机数：002 / 317 / 845
//        String randomPart = RandomUtil.randomNumbers(3);
//
//        // 文件名：3_20260314195055A002.jpg
//        String fileName;
//        if (StrUtil.isNotBlank(ext)) {
//            fileName = mainName + "_" + timePart + "A" + randomPart + "." + ext;
//        } else {
//            fileName = mainName + "_" + timePart + "A" + randomPart;
//        }
//
//        return "store/" + tenantId + "/" + dateDir + "/" + fileName;
//    }
//
//    private FileDO validateFileExists(Long id) {
//        FileDO file = fileMapper.selectById(id);
//        if (file == null) {
//            throw com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception(FILE_NOT_EXISTS);
//        }
//        return file;
//    }
//}