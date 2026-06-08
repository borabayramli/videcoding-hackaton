package com.turkcell.jiracli.agile.decomposition;

import com.turkcell.jiracli.agile.decomposition.dto.Developer;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.yaml.snakeyaml.Yaml;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Loads the team skill matrix from a YAML resource (default: classpath:team.yml).
 * Shape (analiz §17):
 *   team:
 *     - name: ...
 *       skills: [...]
 *       capacity: 40
 *       currentLoad: 12
 *       availability: 1.0
 */
@Service
public class SkillMatrixProvider {

    private static final Logger log = LoggerFactory.getLogger(SkillMatrixProvider.class);

    private final Resource resource;
    private volatile List<Developer> team = List.of();

    public SkillMatrixProvider(@Value("${team.skill-matrix-resource}") Resource resource) {
        this.resource = resource;
    }

    @PostConstruct
    void load() {
        if (!resource.exists()) {
            log.warn("Skill matrix resource not found: {}", resource);
            this.team = List.of();
            return;
        }
        Yaml yaml = new Yaml();
        try (InputStream in = resource.getInputStream()) {
            Map<String, Object> root = yaml.load(in);
            if (root == null || !(root.get("team") instanceof List<?> raw)) {
                log.warn("Skill matrix file empty or malformed.");
                this.team = List.of();
                return;
            }
            List<Developer> parsed = new ArrayList<>();
            for (Object entry : raw) {
                if (entry instanceof Map<?, ?> m) {
                    parsed.add(toDeveloper(m));
                }
            }
            this.team = List.copyOf(parsed);
            log.info("Loaded skill matrix: {} developers", team.size());
        } catch (Exception e) {
            log.error("Failed to parse skill matrix; using empty list", e);
            this.team = List.of();
        }
    }

    public List<Developer> team() {
        return team;
    }

    @SuppressWarnings("unchecked")
    private Developer toDeveloper(Map<?, ?> m) {
        String name = String.valueOf(m.get("name"));
        List<String> skills = m.get("skills") instanceof List<?> ls
                ? ls.stream().map(String::valueOf).toList()
                : List.of();
        int capacity = asInt(m.get("capacity"), 40);
        int currentLoad = asInt(m.get("currentLoad"), 0);
        double availability = asDouble(m.get("availability"), 1.0);
        return new Developer(name, skills, capacity, currentLoad, availability);
    }

    private static int asInt(Object o, int def) {
        return (o instanceof Number n) ? n.intValue() : def;
    }

    private static double asDouble(Object o, double def) {
        return (o instanceof Number n) ? n.doubleValue() : def;
    }
}
