package com.retailmind.server.config;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Configuration;

@Configuration
@MapperScan("com.retailmind.server.mapper")
public class MybatisPlusConfig {
}
