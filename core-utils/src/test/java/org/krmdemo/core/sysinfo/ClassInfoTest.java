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
public class ClassInfoTest {

    private static final Logger log = LoggerFactory.getLogger(ClassInfoTest.class);


    @Test
    @Order(1)
    void testClassInfo_This() {
        ClassInfo thisClassInfo = new ClassInfo(getClass());
        System.out.println("thisClassInfo --> " + dumpAsJsonTxt(thisClassInfo));
    }

    @Test
    @Order(2)
    void testClassInfo_System() {
        ClassInfo systemClassInfo = new ClassInfo(System.class);
        System.out.println("systemClassInfo --> " + dumpAsJsonTxt(systemClassInfo));
    }

    @Test
    @Order(3)
    void testClassInfo_JdbcDriverManager() {
        ClassInfo driverManagerClassInfo = new ClassInfo(DriverManager.class);
        System.out.println("driverManagerClassInfo --> " + dumpAsJsonTxt(driverManagerClassInfo));
    }

    @Test
    @Order(4)
    void testClassInfo_Sl4j() {
        ClassInfo sl4jLoggerClassInfo = new ClassInfo(Logger.class);
        System.out.println("sl4jLoggerClassInfo --> " + dumpAsJsonTxt(sl4jLoggerClassInfo));
    }

    @Test
    @Order(5)
    void testClassInfo_Jackson() {
        ClassInfo objectMapperClassInfo = new ClassInfo(ObjectMapper.class);
        System.out.println("objectMapperClassInfo --> " + dumpAsJsonTxt(objectMapperClassInfo));
    }

    @Test
    void testToStringIsJson() {
        ClassInfo info = new ClassInfo(String.class);
        assertThat(info.toString()).isEqualTo(dumpAsJsonTxt(info)).contains("\"java.lang.String\"");
    }
}
