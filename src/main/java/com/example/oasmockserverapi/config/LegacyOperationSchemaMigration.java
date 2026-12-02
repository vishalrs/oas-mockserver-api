package com.example.oasmockserverapi.config;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.Statement;

import javax.sql.DataSource;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("local")
public class LegacyOperationSchemaMigration implements ApplicationRunner {

    private final DataSource dataSource;

    public LegacyOperationSchemaMigration(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            if (!"H2".equals(connection.getMetaData().getDatabaseProductName())) {
                return;
            }
            String schema = connection.getSchema();
            DatabaseMetaData metadata = connection.getMetaData();
            try (ResultSet columns = metadata.getColumns(connection.getCatalog(), schema, "OPERATIONS", "POSITION")) {
                if (columns.next() && columns.getInt("NULLABLE") == DatabaseMetaData.columnNoNulls) {
                    try (Statement statement = connection.createStatement()) {
                        statement.execute("ALTER TABLE operations ALTER COLUMN position DROP NOT NULL");
                    }
                }
            }
        }
    }
}
