package com.yowyob.hh.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
@EnableConfigurationProperties({KernelClientProperties.class, HhProperties.class})
public class ApplicationConfiguration {
}
