package com.example.rag.chat.agent;

import java.util.Map;
import java.util.Set;

public record AgentToolRequest(Map<String, Object> arguments) {

    public Set<String> argumentNames() {
        return arguments == null ? Set.of() : arguments.keySet();
    }

    public Object get(String name) {
        return arguments == null ? null : arguments.get(name);
    }

    public String getString(String name) {
        Object value = get(name);
        return value == null ? null : String.valueOf(value);
    }
}
