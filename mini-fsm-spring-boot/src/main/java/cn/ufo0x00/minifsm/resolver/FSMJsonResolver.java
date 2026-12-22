package cn.ufo0x00.minifsm.resolver;

import cn.ufo0x00.minifsm.FSM;
import cn.ufo0x00.minifsm.FSMConstant;
import cn.ufo0x00.minifsm.FSMEdge;
import cn.ufo0x00.minifsm.FSMState;
import cn.ufo0x00.minifsm.FSMUtil;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * 使用JSON定义的状态机解析：
 * 只负责把JSON解析成List<FSM>（Gson直接反序列化，
 * 缺省的name为空串、type为normal、edges为空列表），
 * 校验由AbstractFSMResolver统一完成
 */
public class FSMJsonResolver extends AbstractFSMResolver {

    private static final Gson GSON = new Gson();

    private static final Type FSM_LIST_TYPE = new TypeToken<List<FSM>>() {
    }.getType();

    public FSMJsonResolver() {
        super("FSM json resolve error");
    }

    @Override
    protected List<FSM> parse(InputStream in) {
        return normalize(GSON.fromJson(new InputStreamReader(in, StandardCharsets.UTF_8), FSM_LIST_TYPE));
    }

    /**
     * 补齐缺省值：name缺省为空串，type缺省为normal，edges缺省为空列表，字符串统一去两端空白
     */
    private static List<FSM> normalize(List<FSM> fsms) {
        if (Objects.isNull(fsms)) {
            return Collections.emptyList();
        }
        List<FSM> result = new ArrayList<>(fsms.size());
        for (FSM fsm : fsms) {
            if (Objects.isNull(fsm)) {
                result.add(null);
                continue;
            }
            List<FSMState> states = new ArrayList<>();
            if (Objects.nonNull(fsm.getStates())) {
                for (FSMState state : fsm.getStates()) {
                    if (Objects.isNull(state)) {
                        states.add(null);
                        continue;
                    }
                    String type = FSMUtil.trimToNull(state.getType());
                    states.add(new FSMState(FSMUtil.trimToNull(state.getId()), FSMUtil.trimToEmpty(state.getName()),
                            Objects.isNull(type) ? FSMConstant.STATE_TYPE_NORMAL : type));
                }
            }
            List<FSMEdge> edges = Objects.isNull(fsm.getEdges()) ? Collections.<FSMEdge>emptyList() : fsm.getEdges();
            result.add(new FSM(FSMUtil.trimToNull(fsm.getId()), states, edges));
        }
        return result;
    }

}