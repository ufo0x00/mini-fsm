package cn.ufo0x00.minifsm.springboot;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * mini-fsm 配置
 */
@ConfigurationProperties(prefix = "mini-fsm")
public class MiniFsmProperties {

    /**
     * 状态机定义资源位置，支持Spring资源模式，支持xml与json定义，
     * 默认扫描 classpath*:mini-fsm/*.xml 与 classpath*:mini-fsm/*.json
     */
    private List<String> locations = new ArrayList<>(Arrays.asList(
            "classpath*:mini-fsm/*.xml", "classpath*:mini-fsm/*.json"));

    public List<String> getLocations() {
        return locations;
    }

    public void setLocations(List<String> locations) {
        this.locations = locations;
    }

}