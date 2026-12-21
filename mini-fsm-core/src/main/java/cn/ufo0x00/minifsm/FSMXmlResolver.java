package cn.ufo0x00.minifsm;

import java.io.InputStream;
import java.nio.file.Path;
import java.util.List;

/**
 * 使用内部类实现定义的解析
 */
public class FSMXmlResolver {
    /**
     * 解析成状态机
     *
     * @param in
     * @return
     */
    public static List<FSM> resolve(InputStream in) {
        // todo：实现
    }

    public static List<FSM> resolve(Path path) {
        // todo: 调用 resolve(inputstream)
    }

    public static List<FSM> resolve(byte[] bytes) {
        // todo: 调用 resolve(InputStream)
    }

}
