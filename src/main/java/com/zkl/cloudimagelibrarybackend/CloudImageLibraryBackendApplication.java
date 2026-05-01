package com.zkl.cloudimagelibrarybackend;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.EnableAspectJAutoProxy;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
@MapperScan("com.zkl.cloudimagelibrarybackend.mapper")
@EnableAspectJAutoProxy(exposeProxy = true)
public class CloudImageLibraryBackendApplication {

    public static void main(String[] args) {
        SpringApplication.run(CloudImageLibraryBackendApplication.class, args);
    }

}
