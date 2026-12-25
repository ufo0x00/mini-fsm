package cn.ufo0x00.minifsm.springboot;

import org.junit.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * 校验自动装配元数据同时包含 Boot 2 与 Boot 3 两种发现方式：
 * Boot 2 读 META-INF/spring.factories，Boot 3 读 META-INF/spring/...AutoConfiguration.imports
 */
public class AutoConfigurationMetadataTest {

    private static final String AUTO_CONFIGURATION_CLASS = MiniFsmAutoConfiguration.class.getName();

    @Test
    public void springFactoriesListsAutoConfigurationForBoot2() throws IOException {
        String content = read("/META-INF/spring.factories");
        assertTrue(content.contains("org.springframework.boot.autoconfigure.EnableAutoConfiguration"));
        assertTrue(content.contains(AUTO_CONFIGURATION_CLASS));
    }

    @Test
    public void autoConfigurationImportsListsAutoConfigurationForBoot3() throws IOException {
        String content = read("/META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports");
        assertTrue(content.contains(AUTO_CONFIGURATION_CLASS));
    }

    private static String read(String location) throws IOException {
        InputStream in = AutoConfigurationMetadataTest.class.getResourceAsStream(location);
        assertNotNull("resource not found: " + location, in);
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[1024];
            int len;
            while ((len = in.read(buffer)) != -1) {
                out.write(buffer, 0, len);
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } finally {
            in.close();
        }
    }

}
