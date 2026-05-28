package com.nexloko.lkl.server;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 项目的启动类
 *
 *
 * @author jack
 */
@SuppressWarnings("SpringComponentScan") // 忽略 IDEA 无法识别 ${lkl.info.base-package}
@SpringBootApplication(scanBasePackages = {"${lkl.info.base-package}.server", "${lkl.info.base-package}.module"})
public class LklServerApplication {

    public static void main(String[] args) {


        SpringApplication.run(LklServerApplication.class, args);



    }

}
