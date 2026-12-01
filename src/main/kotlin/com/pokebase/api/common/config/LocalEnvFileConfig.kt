package com.pokebase.api.common.config

import org.springframework.beans.factory.config.BeanFactoryPostProcessor
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Profile
import java.nio.file.Path
import kotlin.io.path.readLines

@Configuration(proxyBeanMethods = false)
@Profile("local")
class LocalEnvFileConfig {
    companion object {
        // 데이터베이스에 연결하기 전에 확인하도록, 다른 빈보다 먼저 실행한다.
        @Bean
        @JvmStatic
        fun localEnvFileCheck() = BeanFactoryPostProcessor {
            LocalEnvFile.requireSupported(Path.of(".env").readLines())
        }
    }
}
