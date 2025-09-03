package com.example.demo;

import org.aopalliance.intercept.MethodInterceptor;
import org.aopalliance.intercept.MethodInvocation;
import org.jspecify.annotations.Nullable;
import org.springframework.aop.framework.ProxyFactoryBean;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.BeanRegistrar;
import org.springframework.beans.factory.BeanRegistry;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.beans.factory.support.BeanDefinitionRegistryPostProcessor;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabase;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType;
import org.springframework.jdbc.support.JdbcTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.Assert;

import javax.sql.DataSource;
import java.util.concurrent.atomic.AtomicReference;

//@SpringBootApplication
public class DemoApplication {

//    public static void main(String[] args) {
//        SpringApplication.run(DemoApplication.class, args);
//    }

    static void v3() {

        var applicationContext = new AnnotationConfigApplicationContext(CustomerService3Configuration.class);
        applicationContext.start();
        var customerService = applicationContext.getBean(CustomerService3.class);
        Assert.notNull(customerService, "the customer service must not be null");


    }

    public static void main(String[] args) {

        var applicationContext = new AnnotationConfigApplicationContext(CustomerService3Configuration.class);
        applicationContext.start();
        var customerService = applicationContext.getBean(CustomerService3.class);
        Assert.notNull(customerService, "the customer service must not be null");


    }

}


// "THE SPRING TRIANGLE"
// 1. DI
// 2. Portable Service Abstractions
// 3. AOP


// 1.0
// RAII - resource acquisition is initialization
class CustomerService1 {

    private final DataSource dataSource;

    CustomerService1() {
        this.dataSource = new EmbeddedDatabaseBuilder()
                .setType(EmbeddedDatabaseType.H2)
                .build();
    }
}

// 2.0
// Dependency Injection ("constructors!")
class CustomerService2 {

    private final DataSource dataSource;

    CustomerService2(DataSource dataSource) {
        this.dataSource = dataSource;
    }
}

class CustomerService2Configuration {

    CustomerService2 customerService2() {
        return new CustomerService2(this.dataSource());
    }

    EmbeddedDatabase dataSource() {
        return new EmbeddedDatabaseBuilder()
                .setType(EmbeddedDatabaseType.H2)
                .build();
    }
}

// 3.0
// Spring DI
class CustomerService3 {

    private final DataSource dataSource;

    CustomerService3(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public void save() {
        System.out.println("save");
    }

}

@Configuration
class CustomerService3Configuration {

    @Bean
    CustomerService3 customerService2() {
        return new CustomerService3(this.dataSource());
    }

    @Bean
    EmbeddedDatabase dataSource() {
        return new EmbeddedDatabaseBuilder()
                .setType(EmbeddedDatabaseType.H2)
                .build();
    }
}


// 4.0
// Spring DI
class CustomerService4 extends CustomerService3 {

    private final TransactionTemplate transactionTemplate;

    CustomerService4(DataSource dataSource, TransactionTemplate transactionTemplate) {
        super(dataSource);
        this.transactionTemplate = transactionTemplate;
    }

    @Override
    public void save() {
        CustomerService4 that = this;
        this.transactionTemplate.execute(new TransactionCallback<Object>() {
            @Override
            public @Nullable Object doInTransaction(TransactionStatus status) {
                System.out.println("start transaction");
                that.save();
                System.out.println("stop transaction");
                return null;
            }
        });


    }

}

@Configuration
class CustomerService4Configuration {

    @Bean
    PlatformTransactionManager transactionManager(DataSource dataSource) {
        return new JdbcTransactionManager(dataSource);
    }

    @Bean
    TransactionTemplate transactionTemplate(PlatformTransactionManager transactionManager) {
        return new TransactionTemplate(transactionManager);
    }

    @Bean
    CustomerService4 customerService2() {
        return new CustomerService4(this.dataSource(), );
    }

    @Bean
    EmbeddedDatabase dataSource() {
        return new EmbeddedDatabaseBuilder()
                .setType(EmbeddedDatabaseType.H2)
                .build();
    }
}

// 5.0 - BeanPostProcessors

interface Tx {
}

class CustomerService5
        extends CustomerService3
        implements Tx {

//    CustomerService5 (JdbcClient jdbcClient) {
//        super(null );
//    }

    CustomerService5(DataSource dataSource) {
        super(dataSource);
    }

    @Override
    public void save() {
        System.out.println("save!");
    }

}


class TxBeanPostProcessor implements org.springframework.beans.factory.config.BeanPostProcessor,
        ApplicationContextAware {

    private final AtomicReference<ApplicationContext> applicationContext = new AtomicReference<>();

    @Override
    public @Nullable Object postProcessAfterInitialization(Object bean, String beanName) throws BeansException {

        System.out.println("inspecting " + beanName + " for transaction demarcation");
        if (bean instanceof Tx tx) {
            var pfb = new ProxyFactoryBean();
            pfb.setProxyTargetClass(true);
            pfb.addAdvice(new MethodInterceptor() {
                @Override
                public @Nullable Object invoke(MethodInvocation invocation) throws Throwable {
                    var ac = applicationContext.get();
                    var tt = ac.getBean(TransactionTemplate.class);
                    return tt.execute(new TransactionCallback<Object>() {
                        @Override
                        public @Nullable Object doInTransaction(TransactionStatus status) {
                            try {
                                System.out.println("start tx");
                                return invocation.proceed();
                            } catch (Throwable e) {
                                throw new RuntimeException(e);
                            } finally {
                                System.out.println("stop tx");
                            }
                        }
                    });

                }
            });
            pfb.setTarget(tx);
            for (var i : bean.getClass().getInterfaces())
                pfb.addInterface(i);
            return pfb.getObject();


        }
        return bean;

    }


    @Override
    public void setApplicationContext(ApplicationContext applicationContext) throws BeansException {
        this.applicationContext.set(applicationContext);
    }
}

@Configuration
class CustomerService5Configuration {


    @Bean
    static TxBeanPostProcessor txBeanPostProcessor() {
        return new TxBeanPostProcessor();
    }

    @Bean
    PlatformTransactionManager transactionManager(DataSource dataSource) {
        return new JdbcTransactionManager(dataSource);
    }

    @Bean
    TransactionTemplate transactionTemplate(PlatformTransactionManager transactionManager) {
        return new TransactionTemplate(transactionManager);
    }

    @Bean
    CustomerService5 customerService5(DataSource dataSource) {
        return new CustomerService5(dataSource);
    }

//    @Bean
//    CustomerService5 customerService5(DataSource  db ) {
//        return new CustomerService5(JdbcClient.create(db ));
//    }


    @Bean
    EmbeddedDatabase dataSource() {
        return new EmbeddedDatabaseBuilder()
                .setType(EmbeddedDatabaseType.H2)
                .build();
    }
}

// v6.0
// at this point we have a customerservice and a db, but NOTHING else! no web service, no externalized 12-factor configuration,
// no security, no ... anything.

@Configuration
class CustomerService6Configuration {

    @Bean
    EmbeddedDatabase embeddedDatabase(Environment env) {
        var pw = env.getProperty("spring.datasource.password");
        var user = env.getProperty("spring.datasource.username");
        return new EmbeddedDatabaseBuilder()
                .setType(EmbeddedDatabaseType.H2)
                .build();
    }

}

// v7.0 BeanRegistrars
//

@Configuration
@Import(CustomerService7BeanRegistrar.class)
class CustomerService7Configuration {
}

class CustomerService7BeanRegistrar implements BeanRegistrar {

    @Override
    public void register(BeanRegistry registry, Environment env) {
        registry.registerBean(JdbcTransactionManager.class);
        registry.registerBean(TransactionTemplate.class);
        registry.registerBean(EmbeddedDatabase.class, spec -> spec
                .supplier(x -> new EmbeddedDatabaseBuilder()
                        .setType(EmbeddedDatabaseType.H2)
                        .build()));
        registry.registerBean(CustomerService5.class, spec ->
                spec.supplier(context -> {
                    var dataSourceObjectProvider = context.beanProvider(DataSource.class);
                    var ds = dataSourceObjectProvider.getIfAvailable();
                    return new CustomerService5(ds);
                }));
    }
}

// v8.0 - lifecycle
// ingest (XML, component scanning, java config, beanregistrars, etc.)
//

@Configuration
class CustomerService8Configuration {

    @Bean
    static MyBeanFactoryPostProcessor myBeanFactoryPostProcessor() {
        return new MyBeanFactoryPostProcessor();
    }

    static class MyBeanFactoryPostProcessor implements
            BeanDefinitionRegistryPostProcessor,
            BeanFactoryPostProcessor {

        @Override
        public void postProcessBeanDefinitionRegistry(BeanDefinitionRegistry registry) throws BeansException {
            // todo change the registry!
        }

        @Override
        public void postProcessBeanFactory(ConfigurableListableBeanFactory beanFactory) throws BeansException {
            for (var beanName : beanFactory.getBeanDefinitionNames()) {
                var bd = (BeanDefinition) beanFactory.getBeanDefinition(beanName);
                var clzz = beanFactory.getType(beanName);
                System.out.println("inspecting beanDefinition " + beanName + " of type " + clzz + ".");
            }

        }
    }
}