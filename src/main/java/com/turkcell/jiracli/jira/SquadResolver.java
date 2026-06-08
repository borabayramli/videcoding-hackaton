package com.turkcell.jiracli.jira;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

@Component
public class SquadResolver {

    private final List<Pattern> systemPatterns;

    public SquadResolver(SquadProperties props) {
        this.systemPatterns = props.systemGroupPatterns().stream()
                .map(Pattern::compile)
                .toList();
    }

    public List<String> candidateGroups(JsonNode userJson) {
        List<String> result = new ArrayList<>();
        if (userJson == null) return result;
        JsonNode items = userJson.path("groups").path("items");
        if (!items.isArray()) return result;
        for (JsonNode g : items) {
            String name = g.path("name").asText(null);
            if (name == null || name.isBlank()) continue;
            if (isSystemGroup(name)) continue;
            result.add(name);
        }
        return result;
    }

    private boolean isSystemGroup(String name) {
        for (Pattern p : systemPatterns) {
            if (p.matcher(name).matches()) return true;
        }
        return false;
    }
}
