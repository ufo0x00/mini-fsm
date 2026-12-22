package cn.ufo0x00.minifsm.resolver;

import cn.ufo0x00.minifsm.FSM;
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
 * 校验由FSMBaseResolver统一完成
 */
public class FSMJsonResolver extends FSMBaseResolver {

    private static final Gson GSON = new Gson();

    private static final Type FSM_LIST_TYPE = new TypeToken<List<FSM>>() {
    }.getType();

    public FSMJsonResolver() {
        super("FSM json resolve error");
    }

    @Override
    protected List<FSM> parse(InputStream in) {
        List<FSM> fsms = GSON.fromJson(new InputStreamReader(in, StandardCharsets.UTF_8), FSM_LIST_TYPE);
        return Objects.isNull(fsms) ? Collections.<FSM>emptyList() : normalize(fsms);
    }

    /**
     * 补齐缺省值：name缺省为空串，type缺省为normal，edges缺省为空列表，字符串统一去两端空白
     */
    private static List<FSM> normalize(List<FSM> fsms) {
        List<FSM> result = new ArrayList<>(fsms.size());
        for (FSM fsm : fsms) {
            result.add(Objects.isNull(fsm) ? null : normalizeFsm(fsm));
        }
        return result;
    }

    private static FSM normalizeFsm(FSM fsm) {
        List<FSMState> states = new ArrayList<>();
        if (Objects.nonNull(fsm.getStates())) {
            for (FSMState state : fsm.getStates()) {
                states.add(Objects.isNull(state) ? null : normalizeState(state));
            }
        }
        List<FSMEdge> edges = Objects.nonNull(fsm.getEdges()) ? fsm.getEdges() : Collections.<FSMEdge>emptyList();
        return new FSM(FSMUtil.trimToNull(fsm.getId()), states, edges);
    }

    private static FSMState normalizeState(FSMState state) {
        return new FSMState(FSMUtil.trimToNull(state.getId()), FSMUtil.trimToEmpty(state.getName()),
                typeOrDefault(FSMUtil.trimToNull(state.getType())));
    }

}