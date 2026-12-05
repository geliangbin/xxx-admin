//package com.nexloko.lkl.module.infra.framework.file.config;
//
//import com.nexloko.lkl.module.infra.config.LklFileProperties;
//import com.nexloko.lkl.module.infra.framework.file.core.client.FileClientFactory;
//import com.nexloko.lkl.module.infra.framework.file.core.client.FileClientFactoryImpl;
//import org.springframework.context.annotation.Bean;
//import org.springframework.context.annotation.Configuration;
//
//import javax.validation.Validator;
//
///**
// * 文件自动配置类
// *
// * @author jack
// */
//@Configuration(proxyBeanMethods = false)
//public class LklFileAutoConfiguration {
//
//    @Bean
//    public FileClientFactory fileClientFactory(LklFileProperties fileProperties,
//                                               Validator validator) {
//        return new FileClientFactoryImpl(fileProperties, validator);
//    }
//}