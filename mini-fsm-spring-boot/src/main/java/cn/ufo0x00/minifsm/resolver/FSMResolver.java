package cn.ufo0x00.minifsm.resolver;

import cn.ufo0x00.minifsm.FSM;

import java.io.InputStream;
import java.nio.file.Path;
import java.util.List;

/**
 * 状态机解析门户：XML与JSON两种定义的统一入口，
 * 入参支持String / InputStream / Path / byte[]
 */
public final class FSMResolver {

    private static final FSMXmlResolver XML_RESOLVER = new FSMXmlResolver();

    private static final FSMJsonResolver JSON_RESOLVER = new FSMJsonResolver();

    private FSMResolver() {

    }

    /**
     * 解析XML定义
     *
     * @param in
     * @return
     */
    public static List<FSM> resolveXml(InputStream in) {
        return XML_RESOLVER.resolve(in);
    }

    public static List<FSM> resolveXml(Path path) {
        return XML_RESOLVER.resolve(path);
    }

    public static List<FSM> resolveXml(byte[] bytes) {
        return XML_RESOLVER.resolve(bytes);
    }

    public static List<FSM> resolveXml(String xml) {
        return XML_RESOLVER.resolve(xml);
    }

    /**
     * 解析JSON定义
     *
     * @param in
     * @return
     */
    public static List<FSM> resolveJson(InputStream in) {
        return JSON_RESOLVER.resolve(in);
    }

    public static List<FSM> resolveJson(Path path) {
        return JSON_RESOLVER.resolve(path);
    }

    public static List<FSM> resolveJson(byte[] bytes) {
        return JSON_RESOLVER.resolve(bytes);
    }

    public static List<FSM> resolveJson(String json) {
        return JSON_RESOLVER.resolve(json);
    }

}