package com.greenhouse.common.config;

import com.zaxxer.hikari.HikariDataSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

/**
 * TimescaleDB 数据访问配置。
 * 手动创建 DataSource，不暴露为 Spring Bean，避免干扰主 MySQL 数据源。
 */
@Configuration
public class TimescaleDbConfig {

    @Value("${tsdb.jdbc-url:jdbc:postgresql://127.0.0.1:5433/greenhouse_ts}")
    private String jdbcUrl;

    @Value("${tsdb.username:greenhouse}")
    private String username;

    @Value("${tsdb.password:}")
    private String password;

    @Bean
    public JdbcTemplate tsdbJdbcTemplate() {
        HikariDataSource ds = new HikariDataSource();
        ds.setJdbcUrl(jdbcUrl);
        ds.setUsername(username);
        ds.setPassword(password);
        ds.setDriverClassName("org.postgresql.Driver");
        ds.setMaximumPoolSize(3);
        ds.setMinimumIdle(1);
        ds.setConnectionTimeout(5000);
        ds.setPoolName("TimescaleDB-Pool");
        return new JdbcTemplate(ds);
    }

    @Bean
    public NamedParameterJdbcTemplate tsdbNamedJdbcTemplate(JdbcTemplate tsdbJdbcTemplate) {
        return new NamedParameterJdbcTemplate(tsdbJdbcTemplate);
    }
}
