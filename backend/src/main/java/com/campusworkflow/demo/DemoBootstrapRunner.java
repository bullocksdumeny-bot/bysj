package com.campusworkflow.demo;
import org.springframework.boot.*; import org.springframework.context.annotation.Profile; import org.springframework.core.annotation.Order; import org.springframework.stereotype.Component;
@Component @Profile("demo") @Order(100) public class DemoBootstrapRunner implements ApplicationRunner { private final DemoWorkflowDataInitializer bootstrap; public DemoBootstrapRunner(DemoWorkflowDataInitializer bootstrap){this.bootstrap=bootstrap;} @Override public void run(ApplicationArguments args){bootstrap.bootstrap(System.getenv("DEMO_PASSWORD"));} }
