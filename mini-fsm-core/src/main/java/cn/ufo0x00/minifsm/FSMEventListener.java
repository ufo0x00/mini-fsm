package cn.ufo0x00.minifsm;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 事件处理器订阅的事件名称集合，标注在{@link FSMEventHandler}实现类上
 * 标注后注册时按事件名分桶，{@link FSMEventManager#publish}只回调订阅了该事件的处理器
 * 值为空表示接收全部事件，等同不标注
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Inherited
@Documented
public @interface FSMEventListener {

    /**
     * 订阅的事件名称集合，匹配时忽略大小写与两端空白
     *
     * @return
     */
    String[] value() default {};

}