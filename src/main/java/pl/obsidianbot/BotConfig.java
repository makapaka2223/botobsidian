package pl.obsidianbot;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.util.math.BlockPos;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class BotConfig {
    public boolean hasHome, hasChest;
    public int homeX, homeY, homeZ;
    public int chestX, chestY, chestZ;
    public List<double[]> route = new ArrayList<>();   // trasa HOME -> portal (overworld)
    public String block = "minecraft:obsidian";
    public int stacks = 4;                 // ile stackow zebrac przed odlozeniem do skrzynki
    public boolean disconnectOnDanger = true;
    public int minHealth = 8;              // polowki serc (8 = 4 serca)
    public int playerRadius = 48;          // wykrywanie graczy w poblizu

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("obsidianbot.json");
    }

    public static BotConfig load() {
        try {
            if (Files.exists(path())) {
                BotConfig c = GSON.fromJson(Files.readString(path()), BotConfig.class);
                if (c != null) { if (c.route == null) c.route = new ArrayList<>(); return c; }
            }
        } catch (Exception e) { e.printStackTrace(); }
        return new BotConfig();
    }

    public void save() {
        try { Files.writeString(path(), GSON.toJson(this)); } catch (Exception e) { e.printStackTrace(); }
    }

    public BlockPos home() { return new BlockPos(homeX, homeY, homeZ); }
    public BlockPos chest() { return new BlockPos(chestX, chestY, chestZ); }
}
