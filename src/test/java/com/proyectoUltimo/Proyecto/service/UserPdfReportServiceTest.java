package com.proyectoUltimo.Proyecto.service;

import net.sf.jasperreports.engine.DefaultJasperReportsContext;
import net.sf.jasperreports.engine.JRBand;
import net.sf.jasperreports.engine.JRElement;
import net.sf.jasperreports.engine.JRStyle;
import net.sf.jasperreports.engine.JasperCompileManager;
import net.sf.jasperreports.engine.JasperReport;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.AbstractDataSource;

import javax.sql.DataSource;
import java.io.InputStream;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Types;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UserPdfReportServiceTest {

    @Test
    void generateUsersPdfCompilesOnceAndProducesValidPdfAcrossRepeatedCalls() {
        AtomicInteger closedConnections = new AtomicInteger();
        DataSource dataSource = createStubDataSource(closedConnections);
        UserPdfReportService service = new UserPdfReportServiceImpl(dataSource);

        byte[] firstPdf = service.generateUsersPdf();
        byte[] secondPdf = service.generateUsersPdf();

        assertPdfHeader(firstPdf);
        assertPdfHeader(secondPdf);
        assertEquals(2, closedConnections.get());
    }

    @Test
    void usersJrxmlFitsPrintableColumnWidthAndUsesBundledDejaVuSansFonts() throws Exception {
        JasperReport report;
        try (InputStream templateStream = new ClassPathResource("users.jrxml").getInputStream()) {
            report = JasperCompileManager.compileReport(templateStream);
        }

        int printableWidth = report.getPageWidth() - report.getLeftMargin() - report.getRightMargin();
        assertEquals(555, printableWidth);
        assertEquals(555, report.getColumnWidth(), "columnWidth must match printable page width");
        assertNull(report.getProperty("com.jaspersoft.studio.data.defaultdataadapter"),
                "Legacy Studio adapter metadata should be removed");

        for (JRBand band : report.getAllBands()) {
            if (band == null) {
                continue;
            }
            for (JRElement element : band.getElements()) {
                assertTrue(element.getX() >= 0, "Element x coordinate must be non-negative");
                assertTrue(element.getX() + element.getWidth() <= 555,
                        "Element exceeds printable width 555: x=" + element.getX() + ", width=" + element.getWidth());
            }
        }

        JRStyle[] styles = report.getStyles();
        assertTrue(styles != null && styles.length >= 4, "Expected report styles to be defined");
        for (JRStyle style : styles) {
            assertEquals("DejaVu Sans", style.getFontName(),
                    "Style " + style.getName() + " must use bundled DejaVu Sans font");
        }
    }

    @Test
    void generateUsersPdfEmbedsDejaVuSansWithStrictMissingFontCheck() {
        DefaultJasperReportsContext context = DefaultJasperReportsContext.getInstance();
        String propertyKey = "net.sf.jasperreports.awt.ignore.missing.font";
        String previousValue = context.getProperty(propertyKey);
        context.setProperty(propertyKey, "false");
        try {
            AtomicInteger closedConnections = new AtomicInteger();
            DataSource dataSource = createStubDataSource(closedConnections);
            UserPdfReportService service = new UserPdfReportServiceImpl(dataSource);

            byte[] pdfBytes = service.generateUsersPdf();

            assertPdfHeader(pdfBytes);
            String rawPdf = new String(pdfBytes, StandardCharsets.ISO_8859_1);
            assertTrue(rawPdf.contains("DejaVuSans"), "Exported PDF should embed DejaVuSans font");
            assertEquals(1, closedConnections.get());
        } finally {
            if (previousValue == null) {
                context.removeProperty(propertyKey);
            } else {
                context.setProperty(propertyKey, previousValue);
            }
        }
    }

    private static void assertPdfHeader(byte[] pdfBytes) {
        assertTrue(pdfBytes != null && pdfBytes.length > 5, "Generated PDF should be non-empty");
        String header = new String(pdfBytes, 0, 5, StandardCharsets.US_ASCII);
        assertEquals("%PDF-", header);
    }

    private static DataSource createStubDataSource(AtomicInteger closedConnections) {
        return new AbstractDataSource() {
            @Override
            public Connection getConnection() {
                return createStubConnection(closedConnections);
            }

            @Override
            public Connection getConnection(String username, String password) {
                return createStubConnection(closedConnections);
            }
        };
    }

    private static Connection createStubConnection(AtomicInteger closedConnections) {
        final boolean[] closed = {false};
        return (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (proxy, method, args) -> {
                    String name = method.getName();
                    if ("equals".equals(name)) {
                        return proxy == args[0];
                    }
                    if ("hashCode".equals(name)) {
                        return System.identityHashCode(proxy);
                    }
                    if ("toString".equals(name)) {
                        return "StubJdbcConnection";
                    }
                    if ("prepareStatement".equals(name)) {
                        return createStubPreparedStatement();
                    }
                    if ("getMetaData".equals(name)) {
                        return createStubDatabaseMetaData();
                    }
                    if ("close".equals(name)) {
                        if (!closed[0]) {
                            closed[0] = true;
                            closedConnections.incrementAndGet();
                        }
                        return null;
                    }
                    if ("isClosed".equals(name)) {
                        return closed[0];
                    }
                    if ("getAutoCommit".equals(name)) {
                        return true;
                    }
                    return defaultPrimitive(method.getReturnType());
                });
    }

    private static DatabaseMetaData createStubDatabaseMetaData() {
        return (DatabaseMetaData) Proxy.newProxyInstance(
                DatabaseMetaData.class.getClassLoader(),
                new Class<?>[]{DatabaseMetaData.class},
                (proxy, method, args) -> {
                    String name = method.getName();
                    if ("getDatabaseProductName".equals(name)) {
                        return "PostgreSQL";
                    }
                    if ("toString".equals(name)) {
                        return "StubDatabaseMetaData";
                    }
                    return defaultPrimitive(method.getReturnType());
                });
    }

    private static PreparedStatement createStubPreparedStatement() {
        final boolean[] closed = {false};
        return (PreparedStatement) Proxy.newProxyInstance(
                PreparedStatement.class.getClassLoader(),
                new Class<?>[]{PreparedStatement.class},
                (proxy, method, args) -> {
                    String name = method.getName();
                    if ("equals".equals(name)) {
                        return proxy == args[0];
                    }
                    if ("hashCode".equals(name)) {
                        return System.identityHashCode(proxy);
                    }
                    if ("toString".equals(name)) {
                        return "StubPreparedStatement";
                    }
                    if ("executeQuery".equals(name)) {
                        return createStubResultSet();
                    }
                    if ("close".equals(name)) {
                        closed[0] = true;
                        return null;
                    }
                    if ("isClosed".equals(name)) {
                        return closed[0];
                    }
                    return defaultPrimitive(method.getReturnType());
                });
    }

    private static ResultSet createStubResultSet() {
        final Object[] row = {1, "demo@test.com", "Demo User", "USER"};
        final String[] columns = {"id", "email", "fullname", "role"};
        final int[] rowIndex = {-1};
        final boolean[] lastWasNull = {false};
        final boolean[] closed = {false};

        ResultSetMetaData metaData = (ResultSetMetaData) Proxy.newProxyInstance(
                ResultSetMetaData.class.getClassLoader(),
                new Class<?>[]{ResultSetMetaData.class},
                (proxy, method, args) -> {
                    String name = method.getName();
                    if ("equals".equals(name)) {
                        return proxy == args[0];
                    }
                    if ("hashCode".equals(name)) {
                        return System.identityHashCode(proxy);
                    }
                    if ("toString".equals(name)) {
                        return "StubResultSetMetaData";
                    }
                    if ("getColumnCount".equals(name)) {
                        return columns.length;
                    }
                    if ("getColumnName".equals(name) || "getColumnLabel".equals(name)) {
                        int col = (Integer) args[0];
                        return columns[col - 1];
                    }
                    if ("getColumnType".equals(name)) {
                        int col = (Integer) args[0];
                        return col == 1 ? Types.INTEGER : Types.VARCHAR;
                    }
                    if ("getColumnClassName".equals(name)) {
                        int col = (Integer) args[0];
                        return col == 1 ? Integer.class.getName() : String.class.getName();
                    }
                    if ("getColumnTypeName".equals(name)) {
                        int col = (Integer) args[0];
                        return col == 1 ? "INTEGER" : "VARCHAR";
                    }
                    return defaultPrimitive(method.getReturnType());
                });

        return (ResultSet) Proxy.newProxyInstance(
                ResultSet.class.getClassLoader(),
                new Class<?>[]{ResultSet.class},
                (proxy, method, args) -> {
                    String name = method.getName();
                    if ("equals".equals(name)) {
                        return proxy == args[0];
                    }
                    if ("hashCode".equals(name)) {
                        return System.identityHashCode(proxy);
                    }
                    if ("toString".equals(name)) {
                        return "StubResultSet";
                    }
                    if ("next".equals(name)) {
                        rowIndex[0]++;
                        return rowIndex[0] == 0;
                    }
                    if ("getMetaData".equals(name)) {
                        return metaData;
                    }
                    if ("findColumn".equals(name)) {
                        return resolveColumnIndex(columns, (String) args[0]);
                    }
                    if ("getObject".equals(name)) {
                        int col = args[0] instanceof Integer i ? i : resolveColumnIndex(columns, (String) args[0]);
                        Object value = row[col - 1];
                        lastWasNull[0] = value == null;
                        return value;
                    }
                    if ("getInt".equals(name)) {
                        int col = args[0] instanceof Integer i ? i : resolveColumnIndex(columns, (String) args[0]);
                        Object value = row[col - 1];
                        lastWasNull[0] = value == null;
                        return value instanceof Number n ? n.intValue() : 0;
                    }
                    if ("getLong".equals(name)) {
                        int col = args[0] instanceof Integer i ? i : resolveColumnIndex(columns, (String) args[0]);
                        Object value = row[col - 1];
                        lastWasNull[0] = value == null;
                        return value instanceof Number n ? n.longValue() : 0L;
                    }
                    if ("getString".equals(name)) {
                        int col = args[0] instanceof Integer i ? i : resolveColumnIndex(columns, (String) args[0]);
                        Object value = row[col - 1];
                        lastWasNull[0] = value == null;
                        return value == null ? null : String.valueOf(value);
                    }
                    if ("wasNull".equals(name)) {
                        return lastWasNull[0];
                    }
                    if ("close".equals(name)) {
                        closed[0] = true;
                        return null;
                    }
                    if ("isClosed".equals(name)) {
                        return closed[0];
                    }
                    return defaultPrimitive(method.getReturnType());
                });
    }

    private static int resolveColumnIndex(String[] columns, String columnName) throws SQLException {
        for (int i = 0; i < columns.length; i++) {
            if (columns[i].equalsIgnoreCase(columnName)) {
                return i + 1;
            }
        }
        throw new SQLException("Unknown column: " + columnName);
    }

    private static Object defaultPrimitive(Class<?> returnType) {
        if (returnType == boolean.class) {
            return false;
        }
        if (returnType == int.class) {
            return 0;
        }
        if (returnType == long.class) {
            return 0L;
        }
        if (returnType == short.class) {
            return (short) 0;
        }
        if (returnType == byte.class) {
            return (byte) 0;
        }
        if (returnType == double.class) {
            return 0.0d;
        }
        if (returnType == float.class) {
            return 0.0f;
        }
        if (returnType == char.class) {
            return '\0';
        }
        return null;
    }
}
