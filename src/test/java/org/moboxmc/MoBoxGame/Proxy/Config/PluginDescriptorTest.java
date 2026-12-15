package org.moboxmc.MoBoxGame.Proxy.Config;

import org.junit.Test;
import org.junit.Rule;
import org.junit.rules.TemporaryFolder;
import org.moboxmc.MoBoxGame.Lib.Config.Config;
import org.moboxmc.MoBoxGame.Lib.Config.YamlConfig;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class PluginDescriptorTest {
    @Rule
    public TemporaryFolder temporaryFolder = new TemporaryFolder();

    @Test
    public void pluginDependsOnSharedLib() throws Exception {
        InputStream input = getClass().getClassLoader().getResourceAsStream("plugin.yml");
        try {
            Path descriptor = temporaryFolder.newFile("plugin.yml").toPath();
            Files.copy(input,descriptor,java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            Config config = new YamlConfig(descriptor);
            assertEquals("org.moboxmc.MoBoxGame.Proxy.MoBoxGameProxy",
                    config.getString("main",""));
            assertTrue(config.getStringList("depends").contains("MoBoxGame-Lib"));
            Map<?,?> permissions = (Map<?,?>) config.asMap().get("permissions");
            Map<?,?> vipPermission = (Map<?,?>) permissions.get("moboxgame.proxy.queue.vip");
            assertEquals("false",String.valueOf(vipPermission.get("default")));
            assertTrue(String.valueOf(vipPermission.get("description")).contains("VIP"));
        } finally {
            input.close();
        }
    }
}
