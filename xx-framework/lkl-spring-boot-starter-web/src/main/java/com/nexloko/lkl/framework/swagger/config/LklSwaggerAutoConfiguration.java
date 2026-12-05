package com.nexloko.lkl.framework.swagger.config;

import com.github.xiaoymin.knife4j.spring.configuration.Knife4jAutoConfiguration;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.*;
import org.springdoc.core.customizers.OpenApiBuilderCustomizer;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springdoc.core.customizers.ServerBaseUrlCustomizer;
import org.springdoc.core.providers.JavadocProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static com.nexloko.lkl.framework.web.core.util.WebFrameworkUtils.HEADER_TENANT_ID;

/**
 * Swagger 自动配置类，基于 OpenAPI + Springdoc 实现。
 *
 * 友情提示：
 * 1. Springdoc 文档地址：<a href="https://github.com/springdoc/springdoc-openapi">仓库</a>
 * 2. Swagger 规范，于 2015 更名为 OpenAPI 规范，本质是一个东西
 *
 * @author jack
 */
@AutoConfiguration(before = Knife4jAutoConfiguration.class) // before 原因，保证覆写的 Knife4jOpenApiCustomizer 先生效！相关 https://github.com/YunaiV/ruoyi-vue-pro/issues/954 讨论
@ConditionalOnClass({OpenAPI.class})
@EnableConfigurationProperties(SwaggerProperties.class)
@ConditionalOnProperty(prefix = "springdoc.api-docs", name = "enabled", havingValue = "true", matchIfMissing = true) // 设置为 false 时，禁用
@Import(Knife4jOpenApiCustomizer.class)
public class LklSwaggerAutoConfiguration {

    // ========== 全局 OpenAPI 配置 ==========

    @Bean
    public OpenAPI createApi(SwaggerProperties properties) {
        Map<String, SecurityScheme> securitySchemas = buildSecuritySchemes();
        OpenAPI openAPI = new OpenAPI()
                // 接口信息
                .info(buildInfo(properties))
                // 接口安全配置
                .components(new Components().securitySchemes(securitySchemas))
                .addSecurityItem(new SecurityRequirement().addList(HttpHeaders.AUTHORIZATION));
        securitySchemas.keySet().forEach(key -> openAPI.addSecurityItem(new SecurityRequirement().addList(key)));
        return openAPI;
    }

    /**
     * API 摘要信息
     */
    private Info buildInfo(SwaggerProperties properties) {
        return new Info()
                .title(properties.getTitle())
                .description(properties.getDescription())
                .version(properties.getVersion())
                .contact(new Contact().name(properties.getAuthor()).url(properties.getUrl()).email(properties.getEmail()))
                .license(new License().name(properties.getLicense()).url(properties.getLicenseUrl()));
    }

    /**
     * 安全模式，这里配置通过请求头 Authorization 传递 token 参数
     */
    private Map<String, SecurityScheme> buildSecuritySchemes() {
        Map<String, SecurityScheme> securitySchemes = new HashMap<>();
        SecurityScheme securityScheme = new SecurityScheme()
                .type(SecurityScheme.Type.APIKEY) // 类型
                .name(HttpHeaders.AUTHORIZATION) // 请求头的 name
                .in(SecurityScheme.In.HEADER); // token 所在位置
        securitySchemes.put(HttpHeaders.AUTHORIZATION, securityScheme);
        return securitySchemes;
    }

    /**
     * 自定义 OpenAPI 处理器
     */
    @Bean
    @Primary // 目的：以我们创建的 OpenAPIService Bean 为主，避免一键改包后，启动报错！
    public OpenAPIService openApiBuilder(Optional<OpenAPI> openAPI,
                                         SecurityService securityParser,
                                         SpringDocConfigProperties springDocConfigProperties,
                                         PropertyResolverUtils propertyResolverUtils,
                                         Optional<List<OpenApiBuilderCustomizer>> openApiBuilderCustomizers,
                                         Optional<List<ServerBaseUrlCustomizer>> serverBaseUrlCustomizers,
                                         Optional<JavadocProvider> javadocProvider) {
        return new OpenAPIService(openAPI, securityParser, springDocConfigProperties,
                propertyResolverUtils, openApiBuilderCustomizers, serverBaseUrlCustomizers, javadocProvider);
    }

    // ========== 分组 OpenAPI 配置 ==========

    /**
     * 所有模块的 API 分组。
     *
     * <p>默认关闭，避免 Knife4j 下拉切换时出现 all 分组，导致用户误以为某个模块下展示了全部接口。
     * 如果后续确实需要总览，可以在配置文件中显式开启：lkl.swagger.all-group=true。</p>
     */
    @Bean
    @ConditionalOnProperty(prefix = "lkl.swagger", name = "all-group", havingValue = "true")
    public GroupedOpenApi allGroupedOpenApi() {
        return buildGroupedOpenApi("all", "");
    }

    public static GroupedOpenApi buildGroupedOpenApi(String group) {
        return buildGroupedOpenApi(group, group);
    }

    /**
     * 按 Java 包名构建模块 API 分组。
     *
     * <p>推荐各业务模块使用该方法，而不是只按 URL 前缀分组。原因是部分模块存在历史接口路径，
     * 例如 hotel 模块既有 /hotel/**，也有 /h/**、/lock/**、/internal/**。
     * 按 controller 包扫描可以保证：切换到 hotel 只展示 hotel 模块 controller，
     * 切换到 system 只展示 system 模块 controller，互不串模块。</p>
     *
     * @param group 分组名称，例如 hotel、system、infra
     * @param packagesToScan Controller 所在包，例如 com.nexloko.lkl.module.hotel.controller
     */
    public static GroupedOpenApi buildGroupedOpenApiByPackage(String group, String... packagesToScan) {
        return GroupedOpenApi.builder()
                .group(group)
                .packagesToScan(packagesToScan)
                .addOperationCustomizer((operation, handlerMethod) -> operation
                        .addParametersItem(buildTenantHeaderParameter())
                        .addParametersItem(buildSecurityHeaderParameter()))
                .addOperationCustomizer(buildOperationIdCustomizer())
                .build();
    }

    public static GroupedOpenApi buildGroupedOpenApi(String group, String path) {
        return buildGroupedOpenApi(group, new String[]{path});
    }

    /**
     * 构建指定模块的 API 分组。
     *
     * <p>说明：常规模块一般只需要传入一个路径，例如 system -> /admin-api/system/**。
     * 酒店模块存在历史接口路径，例如 /hotel/**、/h/**、/lock/**，因此这里支持多个路径，
     * 避免 Swagger 下拉框虽然出现 hotel 分组，但部分酒店接口仍然没有被归到 hotel 分组。</p>
     *
     * @param group 分组名称
     * @param paths 模块路径前缀，不需要写 /admin-api 或 /app-api，例如：hotel、h、lock；传空字符串表示所有模块
     */
    public static GroupedOpenApi buildGroupedOpenApi(String group, String... paths) {
        return GroupedOpenApi.builder()
                .group(group)
                .pathsToMatch(buildPathsToMatch(paths))
                .addOperationCustomizer((operation, handlerMethod) -> operation
                        .addParametersItem(buildTenantHeaderParameter())
                        .addParametersItem(buildSecurityHeaderParameter()))
                .addOperationCustomizer(buildOperationIdCustomizer())
                .build();
    }

    /**
     * 把模块路径统一转换成 Springdoc 最终匹配的 API 路径。
     *
     * <p>例如 hotel -> /admin-api/hotel/**、/app-api/hotel/**。
     * 特别注意：path 为空时，需要生成 /admin-api/**，不能生成 /admin-api//**，否则 all 分组可能匹配异常。</p>
     */
    private static String[] buildPathsToMatch(String... paths) {
        Set<String> pathsToMatch = new LinkedHashSet<>();
        if (paths == null || paths.length == 0) {
            addApiPaths(pathsToMatch, "");
        } else {
            for (String path : paths) {
                addApiPaths(pathsToMatch, normalizeApiPath(path));
            }
        }
        return pathsToMatch.toArray(new String[0]);
    }

    private static void addApiPaths(Set<String> pathsToMatch, String path) {
        if (path == null || path.length() == 0) {
            pathsToMatch.add("/admin-api/**");
            pathsToMatch.add("/app-api/**");
            return;
        }
        pathsToMatch.add("/admin-api/" + path + "/**");
        pathsToMatch.add("/app-api/" + path + "/**");
    }

    private static String normalizeApiPath(String path) {
        if (path == null) {
            return "";
        }
        String result = path.trim();
        while (result.startsWith("/")) {
            result = result.substring(1);
        }
        while (result.endsWith("/")) {
            result = result.substring(0, result.length() - 1);
        }
        return result;
    }

    /**
     * 构建 Tenant 物业编号请求头参数
     *
     * @return 多物业参数
     */
    private static Parameter buildTenantHeaderParameter() {
        return new Parameter()
                .name(HEADER_TENANT_ID) // header 名
                .description("物业编号") // 描述
                .in(String.valueOf(SecurityScheme.In.HEADER)) // 请求 header
                .schema(new IntegerSchema()._default(1L).name(HEADER_TENANT_ID).description("物业编号")); // 默认：使用物业编号为 1
    }

    /**
     * 构建 Authorization 认证请求头参数
     *
     * 解决 Knife4j <a href="https://gitee.com/xiaoym/knife4j/issues/I69QBU">Authorize 未生效，请求header里未包含参数</a>
     *
     * @return 认证参数
     */
    private static Parameter buildSecurityHeaderParameter() {
        return new Parameter()
                .name(HttpHeaders.AUTHORIZATION) // header 名
                .description("认证 Token") // 描述
                .in(String.valueOf(SecurityScheme.In.HEADER)) // 请求 header
                .schema(new StringSchema()._default("Bearer test1").name(HEADER_TENANT_ID).description("认证 Token")); // 默认：使用用户编号为 1
    }

    /**
     * 核心：自定义OperationId生成规则，组合「类名前缀 + 方法名」
     *
     * @see <a href="https://github.com/YunaiV/ruoyi-vue-pro/issues/957">app-api 前缀不生效，都是使用 admin-api</a>
     */
    private static OperationCustomizer buildOperationIdCustomizer() {
        return (operation, handlerMethod) -> {
            // 1. 获取控制器类名（如 UserController）
            String className = handlerMethod.getBeanType().getSimpleName();
            // 2. 提取类名前缀（去除 Controller 后缀，如 UserController -> User）
            String classPrefix = className.replaceAll("Controller$", "");
            // 3. 获取方法名（如 list）
            String methodName = handlerMethod.getMethod().getName();
            // 4. 组合生成 operationId（如 User_list）
            String operationId = classPrefix + "_" + methodName;
            // 5. 设置自定义 operationId
            operation.setOperationId(operationId);
            return operation;
        };
    }

}

