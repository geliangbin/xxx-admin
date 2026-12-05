# xxx-admin

## 运行配置

使用 JDK 17 和 Maven。在项目根目录运行构建，启动服务时按需设置 `SPRING_PROFILES_ACTIVE`。默认使用 `dev`。

`xx-server/src/main/resources/application*.yaml` 中的 `${变量名}` 由环境变量或本地配置提供。部署时在运行环境中注入凭据。从项目根目录本地启动时，也可以在下列文件中填写 `变量名=值`。

| 文件 | 用途 |
| --- | --- |
| `.local/application-secrets.properties` | 各环境共用的配置 |
| `.local/secrets-dev.properties` | 开发环境配置 |
| `.local/secrets-test.properties` | 测试环境配置 |
| .local/secrets-prod.properties | 生产环境配置 |
| .local/secrets-self-iot.properties | 自有 IoT 配置 |
| `.local/application-source.properties` | 需要保留的本地功能参数 |

从其他目录启动时，使用环境变量，或通过 `SPRING_CONFIG_ADDITIONAL_LOCATION` 指定外部配置。运行 `.http` 请求时，在 IDE 的 HTTP Client 私有环境中填写请求所需的变量。

## 提交到 GitHub

在解压后的发布目录里初始化 Git，再关联一个空的 GitHub 仓库。`.local/`、`.env` 和 `http-client.private.env.json` 已加入忽略规则。

```sh
git init -b main
git add .
git commit -m "Initial sanitized import"
```
