package com.example.graalvm_aot;

import org.jspecify.annotations.Nullable;
import org.springframework.aot.hint.MemberCategory;
import org.springframework.aot.hint.TypeReference;
import org.springframework.beans.factory.aot.BeanFactoryInitializationAotContribution;
import org.springframework.beans.factory.aot.BeanFactoryInitializationAotProcessor;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Component;

import java.io.Serializable;
import java.util.HashSet;

// 1. resource file loads from classpath
// 2. reflection
// 3. serialization
// 4. jdx proxies
// 5. jni

class MyBeanFactoryInitializationAotProcessor
        implements BeanFactoryInitializationAotProcessor {

    @Override
    public @Nullable BeanFactoryInitializationAotContribution processAheadOfTime(
            ConfigurableListableBeanFactory beanFactory) {
        System.out.println("processAheadOfTime");
        var serializableBeans = new HashSet<TypeReference>();
        for (var beanName : beanFactory.getBeanDefinitionNames()) {
            var beanDefinition = beanFactory.getBeanDefinition(beanName);
            System.out.println("inspecting " + beanName + ".");
            var clzz = beanFactory.getType(beanName);
            if (Serializable.class.isAssignableFrom(clzz)) {
                serializableBeans.add(TypeReference.of(clzz.getName()));
            }
        }

        return (generationContext, beanFactoryInitializationCode) -> {
            for (var s : serializableBeans) {
                var runtimeHints = generationContext.getRuntimeHints();
                runtimeHints.reflection().registerType(s, MemberCategory.values());
                System.out.println("registering RuntimeHint for " + s);
            }
        };
    }
}

//@Scope("session")
@Component
class Cart implements Serializable {
}

@SpringBootApplication
public class GraalvmAotApplication {

    public static void main(String[] args) {
        SpringApplication.run(GraalvmAotApplication.class, args);
    }

    @Bean
    static MyBeanFactoryInitializationAotProcessor myBeanFactoryInitializationAotProcessor() {
        return new MyBeanFactoryInitializationAotProcessor();
    }

    @Bean
    ApplicationRunner runner() {
        return _ -> System.out.println("hello graalvm");
    }
}
