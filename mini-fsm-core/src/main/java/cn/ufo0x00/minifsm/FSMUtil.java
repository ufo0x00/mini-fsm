package cn.ufo0x00.minifsm;

import java.util.Collection;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * 状态机中的工具类
 */
public class FSMUtil implements FSMConstant {
    /**
     * 空白字符串转空字符串，其余去除两端空白
     *
     * @param str
     * @return
     */
    public static String trimToEmpty(String str) {
        return str == null ? EMPTY : str.trim();
    }

    /**
     * 空白字符串转null，其余去除两端空白
     *
     * @param str
     * @return
     */
    public static String trimToNull(String str) {
        String trimmed = trimToEmpty(str);
        return trimmed.isEmpty() ? null : trimmed;
    }

    /**
     * 是否是空白字符串
     *
     * @param str
     * @return
     */
    public static boolean isBlank(String str) {
        return trimToNull(str) == null;
    }

    /**
     * 是否为空
     *
     * @param collection
     * @return
     */
    public static boolean isEmpty(Collection<?> collection) {
        return Objects.isNull(collection) || collection.isEmpty();
    }

    /**
     * 是否为空
     *
     * @param map
     * @return
     */
    public static boolean isEmpty(Map<?, ?> map) {
        return Objects.isNull(map) || map.isEmpty();
    }

    /**
     * 数组判空
     *
     * @param array
     * @return
     */
    public static boolean isEmpty(Object[] array) {
        return Objects.isNull(array) || array.length == 0;
    }

    /**
     * 比对是否相等
     *
     * @param left
     * @param right
     * @return
     */
    public static boolean equalsIgnoreCase(String left, String right) {
        left = trimToEmpty(left);
        right = trimToEmpty(right);
        return !isBlank(left) && !isBlank(right) && left.equalsIgnoreCase(right);
    }

    /**
     * 转成小写
     *
     * @param str
     * @return
     */
    public static String trimToLowerCase(String str) {
        return trimToEmpty(str).toLowerCase(Locale.ROOT);
    }

}