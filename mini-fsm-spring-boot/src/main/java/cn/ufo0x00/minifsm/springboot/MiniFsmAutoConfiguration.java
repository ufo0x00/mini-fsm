package cn.ufo0x00.minifsm.springboot;

import cn.ufo0x00.minifsm.FSM;
import cn.ufo0x00.minifsm.FSMEventHandler;
import cn.ufo0x00.minifsm.FSMEventManager;
import cn.ufo0x00.minifsm.FSMException;
import cn.ufo0x00.minifsm.FSMFactory;
import cn.ufo0x00.minifsm.FSMUtil;
import cn.ufo0x00.minifsm.resolver.FSMResolver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.core.io.support.ResourcePatternResolver;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * mini-fsm 自动装配：
 * 启动时按配置的资源位置解析XML/JSON定义并注册到FSMFactory，
 * 容器中所有FSMEventHandler类型的Bean自动注册到FSMEventManager
 */
@Configuration
@ConditionalOnClass(FSM.class)
@EnableConfigurationProperties(MiniFsmProperties.class)
public class MiniFsmAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public MiniFsmLoader miniFsmLoader(MiniFsmProperties properties, ApplicationContext applicationContext) {
        return new MiniFsmLoader(properties, applicationContext);
    }

    public static class MiniFsmLoader implements InitializingBean, SmartInitializingSingleton {

        private static final Logger LOGGER = LoggerFactory.getLogger(MiniFsmLoader.class);

        private final MiniFsmProperties properties;
        private final ApplicationContext applicationContext;

        public MiniFsmLoader(MiniFsmProperties properties, ApplicationContext applicationContext) {
            this.properties = properties;
            this.applicationContext = applicationContext;
        }

        @Override
        public void afterPropertiesSet() {
            loadFSMList();
        }

        @Override
        public void afterSingletonsInstantiated() {
            registerEventHandlers();
        }

        private void loadFSMList() {
            ResourcePatternResolver resourceResolver = new PathMatchingResourcePatternResolver(applicationContext);
            List<String> locations = properties.getLocations();
            if (FSMUtil.isEmpty(locations)) {
                LOGGER.warn("mini fsm load, no locations configured");
                return;
            }
            for (String location : locations) {
                Resource[] resources;
                try {
                    resources = resourceResolver.getResources(location);
                } catch (IOException e) {
                    throw new FSMException("mini fsm load error, resolve location error, location is " + location
                            + ", msg is " + e.getMessage(), e);
                }
                if (FSMUtil.isEmpty(resources)) {
                    LOGGER.warn("mini fsm load, no resource found, location is {}", location);
                    continue;
                }
                for (Resource resource : resources) {
                    if (!resource.exists()) {
                        LOGGER.warn("mini fsm load, resource not exists, resource is {}", resource);
                        continue;
                    }
                    try (InputStream in = resource.getInputStream()) {
                        List<FSM> fsms = resolve(resource, in);
                        for (FSM fsm : fsms) {
                            FSMFactory.register(fsm.getId(), fsm);
                            LOGGER.info("mini fsm registered, id is {}", fsm.getId());
                        }
                    } catch (IOException e) {
                        throw new FSMException("mini fsm load error, read resource error, resource is " + resource
                                + ", msg is " + e.getMessage(), e);
                    }
                }
            }
        }

        /**
         * 按文件扩展名选择解析器：.xml走FSMResolver.resolveXml，.json走FSMResolver.resolveJson
         */
        private List<FSM> resolve(Resource resource, InputStream in) {
            String filename = FSMUtil.trimToEmpty(resource.getFilename()).toLowerCase(Locale.ROOT);
            if (filename.endsWith(".json")) {
                return FSMResolver.resolveJson(in);
            }
            if (filename.endsWith(".xml")) {
                return FSMResolver.resolveXml(in);
            }
            throw new FSMException("mini fsm load error, unsupported resource file type, resource is " + resource);
        }

        @SuppressWarnings("unchecked")
        private void registerEventHandlers() {
            Map<String, FSMEventHandler> handlers = applicationContext.getBeansOfType(FSMEventHandler.class);
            if (FSMUtil.isEmpty(handlers)) {
                return;
            }
            for (FSMEventHandler handler : handlers.values()) {
                FSMEventManager.register(handler);
            }
            LOGGER.info("mini fsm event handlers registered, size is {}", handlers.size());
        }
    }

}