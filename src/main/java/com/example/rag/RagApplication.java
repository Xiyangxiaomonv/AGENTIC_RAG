package com.example.rag;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.WebApplicationType;

@SpringBootApplication
public class RagApplication {

    public static void main(String[] args) {
        SpringApplication application = new SpringApplication(RagApplication.class);
        if (isNoWebMode(args)) {
            application.setWebApplicationType(WebApplicationType.NONE);
        }
        application.run(args);
    }

    private static boolean isNoWebMode(String[] args) {
        String mode = System.getProperty("app.mode");
        if ("eval".equalsIgnoreCase(mode) || "agent-eval".equalsIgnoreCase(mode)) {
            return true;
        }
        if (args == null) {
            return false;
        }
        for (String arg : args) {
            if ("--app.mode=eval".equalsIgnoreCase(arg)
                    || "app.mode=eval".equalsIgnoreCase(arg)
                    || "--app.mode=agent-eval".equalsIgnoreCase(arg)
                    || "app.mode=agent-eval".equalsIgnoreCase(arg)) {
                return true;
            }
        }
        return false;
    }
}
