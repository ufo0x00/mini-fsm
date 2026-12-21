package cn.ufo0x00.minifsm.springboot;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * mini-fsm 配置
 */
@ConfigurationProperties(prefix = "mini-fsm")
public class MiniFsmProperties {

    /**
     * 状态机XML资源位置，支持Spring资源模式，默认扫描 classpath*:mini-fsm/*.xml
     */
    private List<String> locations = new ArrayList<>(Collections.singletonList("classpath*:mini-fsm/*.xml"));

    public List<String> getLocations() {
        return locations;
    }

    public void setLocations(List<String> locations) {
        this.locations = locations;
    }

}