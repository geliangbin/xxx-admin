package com.nexloko.lkl.module.infra.framework.file.core.client.local;

import cn.hutool.core.io.FileUtil;
import cn.hutool.core.io.IORuntimeException;
import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.module.infra.framework.file.core.client.AbstractFileClient;

import java.io.File;

/**
 * 本地文件客户端
 *
 * 说明：
 * 1. 文件存储到 Linux 本地目录
 * 2. 返回 nginx 静态资源访问地址
 * 3. 不再走 /admin-api/infra/file/.../get/... 这种后端下载接口地址
 *
 * 例如：
 * domain = https://www.nexloko.com/profile/upload
 * path   = store/26/2026/03/14/3_20260314195055A002.jpg
 *
 * 最终返回：
 * https://www.nexloko.com/profile/upload/store/26/2026/03/14/3_20260314195055A002.jpg
 *
 * @author jack
 */
public class LocalFileClient extends AbstractFileClient<LocalFileClientConfig> {

    public LocalFileClient(String clientCode, LocalFileClientConfig config) {
        super(clientCode, config);
    }

    @Override
    protected void doInit() {
        if (config == null) {
            throw new IllegalArgumentException("LocalFileClientConfig 不能为空");
        }
        if (StrUtil.isBlank(config.getBasePath())) {
            throw new IllegalArgumentException("本地文件存储 basePath 不能为空");
        }
        if (StrUtil.isBlank(config.getDomain())) {
            throw new IllegalArgumentException("本地文件访问 domain 不能为空");
        }
    }

    @Override
    public String upload(byte[] content, String path, String type) {
        // 1. 计算最终磁盘路径
        String filePath = getFilePath(path);

        // 2. 确保父目录存在
        File file = new File(filePath);
        File parent = file.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }

        // 3. 写入文件
        FileUtil.writeBytes(content, file);

        // 4. 直接返回静态访问 URL
        return buildFileUrl(path);
    }

    @Override
    public void delete(String path) {
        String filePath = getFilePath(path);
        FileUtil.del(filePath);
    }

    @Override
    public byte[] getContent(String path) {
        String filePath = getFilePath(path);
        try {
            return FileUtil.readBytes(filePath);
        } catch (IORuntimeException ex) {
            if (ex.getMessage() != null && ex.getMessage().startsWith("File not exist:")) {
                return null;
            }
            throw ex;
        }
    }

    /**
     * 获取文件真实磁盘路径
     *
     * 例如：
     * basePath = /profile/upload
     * path     = store/1/2026/03/23/a.png
     *
     * 返回：
     * /profile/upload/store/1/2026/03/23/a.png
     */
    private String getFilePath(String path) {
        String basePath = StrUtil.removeSuffix(config.getBasePath(), "/");
        basePath = StrUtil.removeSuffix(basePath, "\\");
        path = normalizeRelativePath(path);
        return basePath + File.separator + path.replace("/", File.separator);
    }

    /**
     * 生成静态访问地址
     *
     * 例如：
     * domain = https://www.nexloko.com/profile/upload
     * path   = store/1/2026/03/23/a.png
     *
     * 返回：
     * https://www.nexloko.com/profile/upload/store/1/2026/03/23/a.png
     */
    private String buildFileUrl(String path) {
        String domain = StrUtil.removeSuffix(config.getDomain(), "/");
        path = normalizeRelativePath(path);
        return domain + "/" + path;
    }

    /**
     * 标准化相对路径，防止开头多一个 / 或 \
     */
    private String normalizeRelativePath(String path) {
        if (path == null) {
            return "";
        }
        path = path.replace("\\", "/");
        path = StrUtil.removePrefix(path, "/");
        return path;
    }

}