package com.pokebase.api

import org.springframework.boot.test.context.SpringBootTest

// 컨텍스트마다 별도의 H2 데이터베이스를 사용한다.
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.RUNTIME)
@SpringBootTest(properties = [
    "spring.datasource.url=jdbc:h2:mem:\${random.uuid};MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "spring.docker.compose.enabled=false",
])
annotation class JpaIntegrationTest
