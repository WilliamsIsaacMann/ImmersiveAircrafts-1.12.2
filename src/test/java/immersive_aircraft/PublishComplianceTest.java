package immersive_aircraft;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Round-43 publishing compliance guards.
 *
 * <p>Checks that every upstream/third-party license and attribution is present
 * both in the repository and inside the mod jar resources (GPL-3.0 for
 * Immersive Aircraft, MIT + CC BY-NC-SA 4.0 for Create Big Cannons, MIT for
 * Simple Block Physics, Mojang EULA notice for 1.21.1 textures/data) and that
 * the crash-explosion defaults are block-damage OFF and falling-blocks OFF
 * while each toggle still works when enabled.</p>
 */
public class PublishComplianceTest {

    private static String repo(String relative) throws Exception {
        return new String(Files.readAllBytes(Paths.get(relative)), StandardCharsets.UTF_8);
    }

    private static String resource(String path) throws Exception {
        try (InputStream in = PublishComplianceTest.class.getResourceAsStream(path)) {
            assertNotNull(in, "missing packaged resource: " + path);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    private static void assertContainsAll(String text, String label, String... markers) {
        for (String marker : markers) {
            assertTrue(text.contains(marker), label + " missing: " + marker);
        }
    }

    @Test
    public void licenseFilesExistInRepoAndArePackagedIdentically() throws Exception {
        String gpl = repo("LICENSE");
        String thirdParty = repo("LICENSE-thirdparty.txt");
        String cc = repo("LICENSE-CCBYNCSA.md");

        assertEquals(gpl, resource("/LICENSE"), "packaged GPL LICENSE must match repo LICENSE");
        assertEquals(thirdParty, resource("/LICENSE-thirdparty.txt"),
                "packaged LICENSE-thirdparty.txt must match repo copy");
        assertEquals(cc, resource("/LICENSE-CCBYNCSA.md"),
                "packaged LICENSE-CCBYNCSA.md must match repo copy");

        assertContainsAll(gpl, "LICENSE",
                "GNU GENERAL PUBLIC LICENSE", "Version 3, 29 June 2007");
        assertContainsAll(cc, "LICENSE-CCBYNCSA.md",
                "Attribution-NonCommercial-ShareAlike 4.0 International");
    }

    @Test
    public void thirdPartyNoticeCoversEveryUpstreamProjectAndOurGithubPage() throws Exception {
        String notice = repo("LICENSE-thirdparty.txt");
        assertContainsAll(notice, "LICENSE-thirdparty.txt",
                // Immersive Aircraft (GPL-3.0)
                "Immersive Aircraft", "Conczin", "Luke100000", "GPL-3.0",
                "https://github.com/Luke100000/ImmersiveAircraft",
                "https://modrinth.com/mod/immersive-aircraft",
                "https://www.curseforge.com/minecraft/mc-mods/immersive-aircraft",
                // Our GitHub page
                "https://github.com/WilliamsIsaacMann/ImmersiveAircrafts-1.12.2",
                // Create Big Cannons (MIT code + CC BY-NC-SA 4.0 assets)
                "Create Big Cannons", "Cannoneers of Create", "MIT License",
                "Copyright (c) 2022- Cannoneers of Create",
                "CC BY-NC-SA 4.0", "https://creativecommons.org/licenses/by-nc-sa/4.0/",
                "https://github.com/Cannoneers-of-Create/CreateBigCannons",
                "https://modrinth.com/mod/create-big-cannons",
                "explosion_smoke9.png", "explosion_boom2.ogg",
                // Simple Block Physics (MIT)
                "Simple Block Physics", "FerrinEmber",
                "https://modrinth.com/mod/simple-block-physics",
                "https://github.com/FerrinEmber/SimpleBlockPhysics-1.20.1",
                // Mojang / Minecraft EULA
                "Mojang", "Minecraft 1.21.1", "https://www.minecraft.net/eula",
                "https://www.minecraft.net/usage-guidelines",
                // NonCommercial distribution guarantee
                "distributed free of charge");
    }

    @Test
    public void readmeAndMcmodInfoCarryAllLinksAndCredits() throws Exception {
        String readme = repo("README.md");
        assertContainsAll(readme, "README.md",
                "https://github.com/Luke100000/ImmersiveAircraft",
                "https://modrinth.com/mod/immersive-aircraft",
                "https://github.com/Cannoneers-of-Create/CreateBigCannons",
                "https://modrinth.com/mod/create-big-cannons",
                "https://modrinth.com/mod/simple-block-physics",
                "https://github.com/FerrinEmber/SimpleBlockPhysics-1.20.1",
                "https://www.minecraft.net/eula",
                "https://github.com/WilliamsIsaacMann/ImmersiveAircrafts-1.12.2",
                "LICENSE-thirdparty.txt", "LICENSE-CCBYNCSA.md",
                "CC BY-NC-SA 4.0");
        String mcmod = repo("src/main/resources/mcmod.info");
        assertContainsAll(mcmod, "mcmod.info",
                "Conczin", "GPL-3.0", "Create Big Cannons", "Cannoneers of Create",
                "MIT", "CC BY-NC-SA 4.0", "Simple Block Physics", "FerrinEmber",
                "Mojang", "LICENSE-thirdparty.txt",
                "https://github.com/WilliamsIsaacMann/ImmersiveAircrafts-1.12.2");
    }

    @Test
    public void crashExplosionDefaultsAreBlockDamageOffAndFallingBlocksOffButConfigurable() throws Exception {
        String config = repo("src/main/java/immersive_aircraft/config/Config.java");
        assertTrue(config.contains("@BooleanConfigEntry(false)\n    public boolean enableCrashBlockDestruction = false;"),
                "enableCrashBlockDestruction must default to false");
        assertTrue(config.contains("@BooleanConfigEntry(false)\n    public boolean enableCrashFallingBlocks = false;"),
                "enableCrashFallingBlocks must default to false");

        String cbc = repo("src/main/java/immersive_aircraft/cbc/CbcExplosion.java");
        assertContainsAll(cbc, "CbcExplosion.java",
                "boolean blockDamage = Config.getInstance().enableCrashBlockDestruction;",
                "boolean fallingBlocks = Config.getInstance().enableCrashFallingBlocks;",
                "blockDamage ? ModConfig.blockPower * powerMult : 0.0F",
                "false, blockDamage, particlePower",
                "if (blockDamage) {",
                "blockDamage={} fallingBlocks={}");

        String explosion = repo("src/main/java/immersive_aircraft/cbc/EnhancedExplosion.java");
        assertContainsAll(explosion, "EnhancedExplosion.java",
                "if (this.damagesTerrain) {",
                "Config.getInstance().enableCrashFallingBlocks",
                "&& Config.getInstance().enableCrashFallingBlocks");

        String collapse = repo("src/main/java/immersive_aircraft/cbc/BlockCollapseHandler.java");
        assertContainsAll(collapse, "BlockCollapseHandler.java",
                "if (!Config.getInstance().enableCrashFallingBlocks) return;",
                "!ModConfig.blockCollapse || !Config.getInstance().enableCrashFallingBlocks");

        String lang = repo("src/main/resources/assets/immersive_aircraft/lang/en_us.lang");
        assertContainsAll(lang, "en_us.lang",
                "option.immersive_aircraft.enableCrashBlockDestruction=",
                "option.immersive_aircraft.enableCrashFallingBlocks=Crash explosion spawns falling blocks");

        String modConfig = repo("src/main/java/immersive_aircraft/cbc/ModConfig.java");
        assertTrue(modConfig.contains("enableCrashFallingBlocks=true in config/immersive_aircraft.json"),
                "CBC blockCollapse documentation must mention the main falling-blocks toggle");
    }
}
