package org.krmdemo.core.sysinfo;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.slf4j.Logger;

import java.sql.DriverManager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.krmdemo.core.dump.DumpUtils.dumpAsJsonTxt;

/**
 * TODO: get rid of extra garbage in standard output
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class CuClassInfoTest {

    private static final Logger log = LoggerFactory.getLogger(CuClassInfoTest.class);


    @Test
    @Order(1)
    void testClassInfo_This() {
        CuClassInfo thisClassInfo = new CuClassInfo(getClass());
        System.out.println("thisClassInfo --> " + dumpAsJsonTxt(thisClassInfo));
    }

    @Test
    @Order(2)
    void testClassInfo_System() {
        CuClassInfo systemClassInfo = new CuClassInfo(System.class);
        System.out.println("systemClassInfo --> " + dumpAsJsonTxt(systemClassInfo));
    }

    @Test
    @Order(3)
    void testClassInfo_JdbcDriverManager() {
        CuClassInfo driverManagerClassInfo = new CuClassInfo(DriverManager.class);
        System.out.println("driverManagerClassInfo --> " + dumpAsJsonTxt(driverManagerClassInfo));
    }

    @Test
    @Order(4)
    void testClassInfo_Sl4j() {
        CuClassInfo sl4jLoggerClassInfo = new CuClassInfo(Logger.class);
        System.out.println("sl4jLoggerClassInfo --> " + dumpAsJsonTxt(sl4jLoggerClassInfo));
    }

    @Test
    @Order(5)
    void testClassInfo_Jackson() {
        CuClassInfo objectMapperClassInfo = new CuClassInfo(ObjectMapper.class);
        System.out.println("objectMapperClassInfo --> " + dumpAsJsonTxt(objectMapperClassInfo));
    }

    @Test
    void testToStringIsJson() {
        CuClassInfo info = new CuClassInfo(String.class);
        assertThat(info.toString()).isEqualTo(dumpAsJsonTxt(info)).contains("\"java.lang.String\"");
    }
}
