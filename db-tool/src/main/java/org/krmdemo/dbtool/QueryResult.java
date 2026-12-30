package org.krmdemo.dbtool;

import java.sql.Types;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The result of one query, the one model that every output of {@code db-tool} renders: the console table,
 * JSON and YAML now, HTML and SVG later (#301).
 *
 * @param columns   the columns in the order of the query
 * @param rows      the rows, each with one value per column ({@code null} for SQL NULL)
 * @param truncated {@code true} when more rows were there than the limit let through
 * @param millis    how long the query and the fetch took, in milliseconds
 */
public record QueryResult(List<Column> columns, List<List<Object>> rows, boolean truncated, long millis) {

    /**
     * One column of a result.
     *
     * @param name     its label, as the query names it
     * @param typeName the SQL type the database reports ({@code INTEGER}, {@code CHARACTER VARYING} ...)
     * @param sqlType  the type of {@link java.sql.Types}
     */
    public record Column(String name, String typeName, int sqlType) {

        /**
         * @return {@code true} for the numeric SQL types, which the console table aligns to the right
         */
        public boolean numeric() {
            return switch (sqlType) {
                case Types.TINYINT, Types.SMALLINT, Types.INTEGER, Types.BIGINT, Types.REAL, Types.FLOAT,
                     Types.DOUBLE, Types.NUMERIC, Types.DECIMAL -> true;
                default -> false;
            };
        }
    }

    /**
     * @return the rows as maps from the column name to the value, in the order of the columns (for JSON and YAML)
     */
    public List<Map<String, Object>> rowMaps() {
        return rows.stream().map(row -> {
            Map<String, Object> map = new LinkedHashMap<>();
            for (int i = 0; i < columns.size(); i++) {
                map.put(columns.get(i).name(), row.get(i));
            }
            return map;
        }).toList();
    }
}
