package pl.obsidianbot;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Petla: overworld (HOME) -> trasa do portalu -> Nether -> rozkopanie portalu z obsydianu
 * -> zebranie dropu -> /home -> (skrzynka gdy prog) -> od nowa.  Bez Baritone.
 */
public class ObsidianBot {
    public enum State { IDLE, RETURN_HOME, DEPOSIT, WALK_TO_PORTAL, WAIT_NETHER, MINE_FRAME, COLLECT }

    public static final ObsidianBot INSTANCE = new ObsidianBot();

    public final BotConfig cfg = BotConfig.load();
    public State state = State.IDLE;

    // nagrywanie trasy
    public boolean recording;
    private List<double[]> recBuf = new ArrayList<>();

    private int timer, statusTimer, routeIdx, homeTries;
    private BlockPos arrival, mineTarget;
    private int mineTimer;
    private final Set<BlockPos> skip = new HashSet<>();
    private int lastClickIdx = -1, clickTries;
    private int trips;

    public boolean isRunning() { return state != State.IDLE; }
    public int routeSize() { return recording ? recBuf.size() : cfg.route.size(); }

    // ================= nagrywanie =================
    public void toggleRecording(MinecraftClient mc) {
        if (mc.player == null) return;
        if (!recording) {
            recBuf = new ArrayList<>();
            recBuf.add(new double[]{mc.player.getX(), mc.player.getY(), mc.player.getZ()});
            recording = true;
            msg(mc, "§aNagrywanie trasy: przejdz z HOME do srodka portalu, potem otworz menu (K) i zakoncz.");
        } else {
            recording = false;
            recBuf.add(new double[]{mc.player.getX(), mc.player.getY(), mc.player.getZ()});
            cfg.route = recBuf;
            cfg.save();
            msg(mc, "§aTrasa zapisana (" + cfg.route.size() + " punktow).");
        }
    }

    // ================= start / stop =================
    public void toggle(MinecraftClient mc) {
        if (isRunning()) stop(mc, "Zatrzymano recznie."); else start(mc);
    }

    public void start(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        if (p == null) return;
        if (recording) { msg(mc, "§cNajpierw zakoncz nagrywanie trasy."); return; }
        if (!cfg.hasHome || !cfg.hasChest || cfg.route.size() < 2) {
            msg(mc, "§cUstaw HOME, SKRZYNKE i nagraj TRASE do portalu (menu K).");
            return;
        }
        if (blockOf() == net.minecraft.block.Blocks.AIR) { msg(mc, "§cZle ID bloku: " + cfg.block); return; }
        trips = 0;
        if (inNether(mc)) {
            arrival = p.getBlockPos();
            enter(State.MINE_FRAME);
        } else if (dist(p, cfg.home()) > 4) {
            enter(State.RETURN_HOME);
        } else {
            afterHome(mc);
        }
        msg(mc, "§aStart bota.");
    }

    public void stop(MinecraftClient mc, String reason) {
        releaseKeys(mc);
        if (mc.interactionManager != null) mc.interactionManager.cancelBlockBreaking();
        if (mc.player != null) msg(mc, "§e" + reason);
        state = State.IDLE;
    }

    // ================= tick =================
    public void tick(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        if (recording && p != null) {
            double[] last = recBuf.get(recBuf.size() - 1);
            if (Math.hypot(p.getX() - last[0], p.getZ() - last[2]) >= 1.2 || Math.abs(p.getY() - last[1]) >= 1.0)
                recBuf.add(new double[]{p.getX(), p.getY(), p.getZ()});
        }
        if (state == State.IDLE) return;
        if (p == null || mc.world == null) { state = State.IDLE; return; }
        timer++;

        if (dangerCheck(mc)) return;

        if (++statusTimer >= 20) {
            statusTimer = 0;
            p.sendMessage(Text.literal("§6[ObsidianBot] §f" + state + " §7| " + count(p) + "/" + cfg.stacks * 64 + " | tury: " + trips), true);
        }

        switch (state) {
            case RETURN_HOME -> {
                releaseKeys(mc);
                boolean near = !inNether(mc) && dist(p, cfg.home()) < 3.5;
                if (near && timer > 20) { afterHome(mc); break; }
                if (timer % 100 == 5) {
                    if (++homeTries > 12) { stop(mc, "/home nie dziala - zatrzymano."); break; }
                    p.networkHandler.sendChatCommand("home");
                }
            }
            case DEPOSIT -> deposit(mc, p);
            case WALK_TO_PORTAL -> {
                if (inNether(mc)) { arrival = p.getBlockPos(); enter(State.MINE_FRAME); break; }
                if (inPortal(mc, p)) { releaseKeys(mc); enter(State.WAIT_NETHER); break; }
                if (routeIdx >= cfg.route.size()) { releaseKeys(mc); enter(State.WAIT_NETHER); break; }
                double[] w = cfg.route.get(routeIdx);
                Vec3d t = new Vec3d(w[0], w[1], w[2]);
                double dh = Math.hypot(p.getX() - t.x, p.getZ() - t.z);
                boolean passed = false;
                if (routeIdx + 1 < cfg.route.size()) {
                    double[] n = cfg.route.get(routeIdx + 1);
                    passed = dh < 2.5 && Math.hypot(p.getX() - n[0], p.getZ() - n[2]) < Math.hypot(t.x - n[0], t.z - n[2]);
                }
                if ((dh < 0.9 && Math.abs(p.getY() - t.y) < 1.5) || passed) { routeIdx++; break; }
                if (timer > 3000) { stop(mc, "Trasa trwa za dlugo - zatrzymano."); break; }
                walkTo(mc, t, false);
            }
            case WAIT_NETHER -> {
                if (inNether(mc)) { arrival = p.getBlockPos(); enter(State.MINE_FRAME); break; }
                if (inPortal(mc, p)) {
                    releaseKeys(mc);                       // stoimy w portalu i czekamy na teleport
                } else {
                    BlockPos pb = nearestPortal(mc, p);    // nie stoimy w portalu -> wejdz do najblizszego
                    if (pb != null) walkTo(mc, Vec3d.ofBottomCenter(pb), false);
                    else releaseKeys(mc);
                }
                if (timer > 600) stop(mc, "Portal nie przeniosl do Netheru - sprawdz trase.");
            }
            case MINE_FRAME -> mineFrame(mc, p);
            case COLLECT -> {
                if (!inNether(mc)) { enter(State.RETURN_HOME); break; }
                ItemEntity it = nearestItem(mc, p);
                if (timer < 15) { releaseKeys(mc); break; }
                if (it == null || timer > 500) {
                    releaseKeys(mc);
                    trips++;
                    enter(State.RETURN_HOME);
                    break;
                }
                walkTo(mc, it.getPos(), true);
            }
            default -> {}
        }
    }

    // ================= po powrocie na home =================
    private void afterHome(MinecraftClient mc) {
        releaseKeys(mc);
        ClientPlayerEntity p = mc.player;
        if (count(p) >= cfg.stacks * 64 || freeSlots(p) < 3) enter(State.DEPOSIT);
        else { routeIdx = 0; enter(State.WALK_TO_PORTAL); }
    }

    // ================= kopanie ramy portalu =================
    private void mineFrame(MinecraftClient mc, ClientPlayerEntity p) {
        if (!inNether(mc)) { enter(State.RETURN_HOME); return; }
        releaseKeys(mc);
        if (timer < 40) return;                              // poczekaj na zaladowanie chunkow
        if (!selectPickaxe(p)) { stop(mc, "Brak sprawnego kilofa (ma byc na pasku 1-9)."); return; }
        if (freeSlots(p) == 0) { finishMining(mc); return; }

        if (mineTarget == null || mc.world.getBlockState(mineTarget).getBlock() != blockOf()) {
            mineTarget = findBlock(mc, p);
            mineTimer = 0;
            mc.interactionManager.cancelBlockBreaking();
        }
        if (mineTarget == null) { finishMining(mc); return; }

        lookAt(p, Vec3d.ofCenter(mineTarget));
        mc.interactionManager.updateBlockBreakingProgress(mineTarget, Direction.UP);
        if (++mineTimer > 400) { skip.add(mineTarget); mineTarget = null; }
    }

    private void finishMining(MinecraftClient mc) {
        mc.interactionManager.cancelBlockBreaking();
        mineTarget = null;
        skip.clear();
        enter(State.COLLECT);
    }

    private BlockPos findBlock(MinecraftClient mc, ClientPlayerEntity p) {
        Vec3d eye = p.getEyePos();
        BlockPos base = p.getBlockPos();
        BlockPos floor = base.down();
        Block target = blockOf();
        BlockPos best = null; double bd = 1e9;
        for (int dx = -5; dx <= 5; dx++) for (int dy = -5; dy <= 5; dy++) for (int dz = -5; dz <= 5; dz++) {
            BlockPos b = base.add(dx, dy, dz);
            if (b.equals(floor) || skip.contains(b)) continue;
            if (mc.world.getBlockState(b).getBlock() != target) continue;
            double d = eye.squaredDistanceTo(Vec3d.ofCenter(b));
            if (d <= 4.2 * 4.2 && d < bd) { bd = d; best = b; }
        }
        if (best != null) return best;
        // na koncu blok pod nogami - tylko gdy pod nim jest solidny grunt (zeby nie spasc w lawe/pustke)
        if (!skip.contains(floor) && mc.world.getBlockState(floor).getBlock() == target) {
            BlockPos under = floor.down();
            BlockState us = mc.world.getBlockState(under);
            if (us.isSolidBlock(mc.world, under) && us.getFluidState().isEmpty()) return floor;
        }
        return null;
    }

    private ItemEntity nearestItem(MinecraftClient mc, ClientPlayerEntity p) {
        Item item = itemOf();
        Box box = new Box(arrival).expand(8, 4, 8);
        ItemEntity best = null; double bd = 1e9;
        for (ItemEntity e : mc.world.getEntitiesByClass(ItemEntity.class, box, x -> x.getStack().isOf(item) && x.isAlive())) {
            double d = e.squaredDistanceTo(p);
            if (d < bd) { bd = d; best = e; }
        }
        return best;
    }

    // ================= skrzynka =================
    private void deposit(MinecraftClient mc, ClientPlayerEntity p) {
        releaseKeys(mc);
        if (!(mc.currentScreen instanceof GenericContainerScreen gs)) {
            if (mc.currentScreen != null) return;
            if (timer > 600) { stop(mc, "Nie mozna otworzyc skrzynki."); return; }
            if (timer % 40 == 1) {
                BlockPos c = cfg.chest();
                BlockHitResult hit = new BlockHitResult(Vec3d.ofCenter(c), Direction.UP, c, false);
                mc.interactionManager.interactBlock(p, Hand.MAIN_HAND, hit);
            }
            return;
        }
        if (timer % 6 != 0) return;
        GenericContainerScreenHandler h = gs.getScreenHandler();
        int chestSlots = h.getRows() * 9;
        Item item = itemOf();
        for (int i = chestSlots; i < h.slots.size(); i++) {
            if (h.getSlot(i).getStack().isOf(item)) {
                if (i == lastClickIdx) {
                    if (++clickTries > 5) { p.closeHandledScreen(); stop(mc, "Skrzynka pelna!"); return; }
                } else { lastClickIdx = i; clickTries = 0; }
                mc.interactionManager.clickSlot(h.syncId, i, 0, SlotActionType.QUICK_MOVE, p);
                return;
            }
        }
        p.closeHandledScreen();
        routeIdx = 0;
        enter(State.WALK_TO_PORTAL);
    }

    private boolean inPortal(MinecraftClient mc, ClientPlayerEntity p) {
        BlockPos f = p.getBlockPos();
        return mc.world.getBlockState(f).isOf(net.minecraft.block.Blocks.NETHER_PORTAL)
            || mc.world.getBlockState(f.up()).isOf(net.minecraft.block.Blocks.NETHER_PORTAL);
    }

    private BlockPos nearestPortal(MinecraftClient mc, ClientPlayerEntity p) {
        BlockPos base = p.getBlockPos();
        BlockPos best = null; double bd = 1e9;
        for (int dx = -7; dx <= 7; dx++) for (int dy = -2; dy <= 3; dy++) for (int dz = -7; dz <= 7; dz++) {
            BlockPos b = base.add(dx, dy, dz);
            if (!mc.world.getBlockState(b).isOf(net.minecraft.block.Blocks.NETHER_PORTAL)) continue;
            double d = Math.hypot(b.getX() + 0.5 - p.getX(), b.getZ() + 0.5 - p.getZ()) + Math.abs(b.getY() - base.getY()) * 0.5;
            if (d < bd) { bd = d; best = b; }
        }
        return best;
    }

    // ================= ruch =================
    private void walkTo(MinecraftClient mc, Vec3d t, boolean safe) {
        ClientPlayerEntity p = mc.player;
        Vec3d eye = p.getEyePos();
        double dx = t.x - p.getX(), dz = t.z - p.getZ();
        p.setYaw((float) (MathHelper.atan2(dz, dx) * 57.29577951308232) - 90f);
        p.setPitch(0f);
        boolean ok = !safe || groundAhead(mc, p);
        mc.options.forwardKey.setPressed(ok);
        mc.options.sprintKey.setPressed(false);
        mc.options.jumpKey.setPressed(ok && p.isOnGround() && (p.horizontalCollision || t.y > p.getY() + 0.6));
    }

    private boolean groundAhead(MinecraftClient mc, ClientPlayerEntity p) {
        double yaw = Math.toRadians(p.getYaw());
        double ax = p.getX() - Math.sin(yaw) * 1.0, az = p.getZ() + Math.cos(yaw) * 1.0;
        BlockPos b = BlockPos.ofFloored(ax, p.getY() - 0.5, az);
        BlockState s = mc.world.getBlockState(b);
        if (!s.getFluidState().isEmpty()) return false;
        if (!s.getCollisionShape(mc.world, b).isEmpty()) return true;
        BlockPos b2 = b.down();
        BlockState s2 = mc.world.getBlockState(b2);
        return s2.getFluidState().isEmpty() && !s2.getCollisionShape(mc.world, b2).isEmpty();
    }

    private void lookAt(ClientPlayerEntity p, Vec3d t) {
        Vec3d e = p.getEyePos();
        double dx = t.x - e.x, dy = t.y - e.y, dz = t.z - e.z;
        p.setYaw((float) (MathHelper.atan2(dz, dx) * 57.29577951308232) - 90f);
        p.setPitch((float) -(MathHelper.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * 57.29577951308232));
    }

    private void releaseKeys(MinecraftClient mc) {
        mc.options.forwardKey.setPressed(false);
        mc.options.sprintKey.setPressed(false);
        mc.options.jumpKey.setPressed(false);
    }

    // ================= bezpieczenstwo =================
    private boolean dangerCheck(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        if (p.getHealth() < cfg.minHealth) { danger(mc, "Niskie HP!"); return true; }
        for (PlayerEntity o : mc.world.getPlayers()) {
            if (o != p && o.squaredDistanceTo(p) < (double) cfg.playerRadius * cfg.playerRadius) {
                danger(mc, "Gracz w poblizu: " + o.getName().getString());
                return true;
            }
        }
        return false;
    }

    private void danger(MinecraftClient mc, String reason) {
        releaseKeys(mc);
        mc.interactionManager.cancelBlockBreaking();
        state = State.IDLE;
        if (cfg.disconnectOnDanger) {
            mc.player.networkHandler.getConnection().disconnect(Text.literal("[ObsidianBot] " + reason));
        } else {
            msg(mc, "§c" + reason);
        }
    }

    // ================= helpers =================
    private void enter(State s) {
        state = s; timer = 0; lastClickIdx = -1; clickTries = 0;
        if (s != State.RETURN_HOME) homeTries = 0;
        if (s != State.MINE_FRAME) { mineTarget = null; }
    }

    private void msg(MinecraftClient mc, String m) {
        if (mc.player != null) mc.player.sendMessage(Text.literal("§6[ObsidianBot] §r" + m), false);
    }

    private boolean inNether(MinecraftClient mc) { return mc.world.getRegistryKey() == World.NETHER; }

    public Block blockOf() {
        Identifier id = Identifier.tryParse(cfg.block);
        return id == null ? net.minecraft.block.Blocks.AIR : Registries.BLOCK.get(id);
    }

    public Item itemOf() { return blockOf().asItem(); }

    private int count(ClientPlayerEntity p) {
        Item it = itemOf(); int n = 0;
        for (int i = 0; i < 36; i++) { ItemStack s = p.getInventory().getStack(i); if (s.isOf(it)) n += s.getCount(); }
        return n;
    }

    private int freeSlots(ClientPlayerEntity p) {
        int n = 0;
        for (int i = 0; i < 36; i++) if (p.getInventory().getStack(i).isEmpty()) n++;
        return n;
    }

    /** Wybiera na pasku (1-9) diamentowy/netherytowy kilof z zapasem wytrzymalosci. */
    private boolean selectPickaxe(ClientPlayerEntity p) {
        for (int i = 0; i < 9; i++) {
            ItemStack s = p.getInventory().getStack(i);
            String id = Registries.ITEM.getId(s.getItem()).getPath();
            if ((id.equals("diamond_pickaxe") || id.equals("netherite_pickaxe")) && s.getMaxDamage() - s.getDamage() > 15) {
                p.getInventory().selectedSlot = i;
                return true;
            }
        }
        return false;
    }

    private double dist(ClientPlayerEntity p, BlockPos b) { return p.getPos().distanceTo(Vec3d.ofBottomCenter(b)); }
}
