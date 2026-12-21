package cn.ufo0x00.minifsm;

/**
 * 运行时异常
 */
public class FSMException extends RuntimeException {
    public FSMException(String message) {
        super(message);
    }

    public FSMException(String message, Throwable cause) {
        super(message, cause);
    }
}
