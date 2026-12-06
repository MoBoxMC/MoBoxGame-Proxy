package org.moboxmc.MoBoxGame.Proxy.Config;

import org.junit.Test;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

import java.io.InputStream;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class PluginDescriptorTest {
    @Test
    @SuppressWarnings("unchecked")
    public void pluginDependsOnSharedLib() throws Exception {
        InputStream input = getClass().getClassLoader().getResourceAsStream("plugin.yml");
        try {
            Yaml yaml = new Yaml(new SafeConstructor());
            Map<?,?> root = (Map<?,?>) yaml.load(input);
            assertEquals("org.moboxmc.MoBoxGame.Proxy.MoBoxGameProxy",root.get("main"));
            List<?> depends = (List<?>) root.get("depends");
            assertTrue(depends.contains("MoBoxGame-Lib"));
        } finally {
            input.close();
        }
    }
}
