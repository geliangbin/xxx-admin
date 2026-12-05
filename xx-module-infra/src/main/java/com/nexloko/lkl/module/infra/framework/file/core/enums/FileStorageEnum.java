package com.nexloko.lkl.module.infra.framework.file.core.enums;

import cn.hutool.core.util.ArrayUtil;
import com.nexloko.lkl.module.infra.framework.file.core.client.FileClient;
import com.nexloko.lkl.module.infra.framework.file.core.client.FileClientConfig;
import com.nexloko.lkl.module.infra.framework.file.core.client.ftp.FtpFileClient;
import com.nexloko.lkl.module.infra.framework.file.core.client.ftp.FtpFileClientConfig;
import com.nexloko.lkl.module.infra.framework.file.core.client.local.LocalFileClient;
import com.nexloko.lkl.module.infra.framework.file.core.client.local.LocalFileClientConfig;
import com.nexloko.lkl.module.infra.framework.file.core.client.s3.S3FileClient;
import com.nexloko.lkl.module.infra.framework.file.core.client.s3.S3FileClientConfig;
import com.nexloko.lkl.module.infra.framework.file.core.client.sftp.SftpFileClient;
import com.nexloko.lkl.module.infra.framework.file.core.client.sftp.SftpFileClientConfig;
import lombok.AllArgsConstructor;
import lombok.Getter;

@AllArgsConstructor
@Getter
public enum FileStorageEnum {

    LOCAL("local", LocalFileClientConfig.class, LocalFileClient.class),
    FTP("ftp", FtpFileClientConfig.class, FtpFileClient.class),
    SFTP("sftp", SftpFileClientConfig.class, SftpFileClient.class),
    S3("s3", S3FileClientConfig.class, S3FileClient.class);

    private final String storage;
    private final Class<? extends FileClientConfig> configClass;
    private final Class<? extends FileClient> clientClass;

    public static FileStorageEnum getByStorage(String storage) {
        return ArrayUtil.firstMatch(item -> item.getStorage().equalsIgnoreCase(storage), values());
    }
}