package com.game.buildingstory.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * 기존 H2 세이브 파일에서 Hibernate가 ENUM 제약으로 생성한 컬럼을 VARCHAR로 완화해
 * 새 enum 상수(BARGAIN, UNDER_5, OVER_5, OVERHEAT 등) 추가 시 기존 저장 데이터가 깨지지 않게 한다.
 */
@Component
public class H2EnumColumnMigration implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(H2EnumColumnMigration.class);
    private final JdbcTemplate jdbcTemplate;

    public H2EnumColumnMigration(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            jdbcTemplate.execute("ALTER TABLE building_offer ALTER COLUMN valuation_status VARCHAR(32)");
        } catch (Exception ex) {
            log.debug("Skipping valuation_status column migration: {}", ex.getMessage());
        }
    }
}
