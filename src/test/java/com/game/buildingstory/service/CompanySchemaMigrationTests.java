package com.game.buildingstory.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;

/** 예전 저장 파일은 계약 종류가 네 가지로 고정된 열이라 중견계약을 저장하지 못한다. */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:company-schema-migration-test;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class CompanySchemaMigrationTests {
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private CompanySchemaMigration migration;

    @Test
    void contractTypeColumnAcceptsNewTypesInOldSaves() {
        jdbcTemplate.execute("ALTER TABLE company_customer_contract ALTER COLUMN contract_type "
                + "ENUM('TRIAL', 'NORMAL', 'LARGE', 'STRATEGIC')");
        assertThat(columnType()).isEqualTo("ENUM");

        migration.run(null);

        assertThat(columnType()).isEqualTo("CHARACTER VARYING");
    }

    private String columnType() {
        return jdbcTemplate.queryForObject("SELECT DATA_TYPE FROM INFORMATION_SCHEMA.COLUMNS "
                + "WHERE TABLE_NAME = 'COMPANY_CUSTOMER_CONTRACT' AND COLUMN_NAME = 'CONTRACT_TYPE'", String.class);
    }
}
