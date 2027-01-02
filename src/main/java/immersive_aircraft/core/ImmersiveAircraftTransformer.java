package immersive_aircraft.core;

import net.minecraft.launchwrapper.IClassTransformer;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * Tiny ASM coremod transformer for Immersive Aircraft (1.12.2 Forge).
 *
 * <p>Injected hooks (upstream mixin equivalents for sneak-dismount / rider crouch state):</p>
 * <ul>
 *   <li>{@code EntityPlayer.updateRidden()V} (SRG func_70098_U): the
 *       {@code this.isSneaking()} virtual call that guards the vanilla dismount is replaced by
 *       {@code VehicleCoreHooks.isSneakingForVehicleDismount(this)} so holding Shift while
 *       riding a vehicle never ejects the rider.</li>
 *   <li>{@code EntityPlayerSP.isSneaking()Z} (SRG func_70093_af): an early
 *       {@code if (VehicleCoreHooks.hidesSneakWhileRiding(this)) return false;} prefix hides
 *       the sneak/crouch state while riding a vehicle.</li>
 *   <li>{@code NetHandlerPlayServer.processVehicleMove(CPacketVehicleMove)V}
 *       (SRG func_184338_a): after the vanilla pilot/lowest-vehicle guard, a vehicle piloted by
 *       the player is routed to {@code VehicleCoreHooks.handleTrustedVehicleMove(...)} instead
 *       of the vanilla moved-too-quickly / moved-wrongly anti-cheat, which sent
 *       {@code SPacketMoveVehicle} corrections that teleported the plane backwards after
 *       chunk-generation server stalls ("plane flashes when new chunks generate/load").</li>
 * </ul>
 *
 * <p>Class names stay MCP in production (only members are SRG), so both MCP and SRG method
 * names are matched. The patched methods are stack-verified by JUnit tests against the real
 * 1.12.2 classes from the Gradle compile classpath.</p>
 */
public final class ImmersiveAircraftTransformer implements IClassTransformer {
    private static final String ENTITY_PLAYER = "net/minecraft/entity/player/EntityPlayer";
    private static final String ENTITY_PLAYER_SP = "net/minecraft/client/entity/EntityPlayerSP";
    private static final String NET_HANDLER_PLAY_SERVER = "net/minecraft/network/NetHandlerPlayServer";

    private static final String HOOKS = "immersive_aircraft/core/VehicleCoreHooks";

    private static final String DISMOUNT_HOOK = "isSneakingForVehicleDismount";
    private static final String DISMOUNT_DESC = "(Lnet/minecraft/entity/player/EntityPlayer;)Z";
    private static final String CROUCH_HOOK = "hidesSneakWhileRiding";
    private static final String CROUCH_DESC = "(Ljava/lang/Object;)Z";
    private static final String VEHICLE_ENTITY_HOOK = "isVehicleEntity";
    private static final String VEHICLE_ENTITY_DESC = "(Lnet/minecraft/entity/Entity;)Z";
    private static final String VEHICLE_MOVE_HOOK = "handleTrustedVehicleMove";
    private static final String VEHICLE_MOVE_DESC = "(Lnet/minecraft/network/NetHandlerPlayServer;"
            + "Lnet/minecraft/network/play/client/CPacketVehicleMove;Lnet/minecraft/entity/Entity;)V";
    private static final String VEHICLE_MOVE_MCP = "processVehicleMove";
    private static final String VEHICLE_MOVE_SRG = "func_184338_a";
    private static final String VEHICLE_MOVE_PACKET_DESC = "(Lnet/minecraft/network/play/client/CPacketVehicleMove;)V";
    private static final String LOWEST_RIDDEN_ENT_MCP = "lowestRiddenEnt";
    private static final String LOWEST_RIDDEN_ENT_SRG = "field_184355_r";
    private static final String NET_HANDLER_PLAY_SERVER_DOTTED = "net.minecraft.network.NetHandlerPlayServer";

    private static final String TAG = "[ImmersiveAircraft/ASM] ";

    private static final Set<String> PATCHED = Collections.synchronizedSet(new HashSet<String>());

    public ImmersiveAircraftTransformer() {
        System.out.println(TAG + "transformer created");
    }

    /** True when this transformer successfully patched the given Minecraft class (dotted name). */
    public static boolean wasPatched(String dottedClassName) {
        return PATCHED.contains(dottedClassName);
    }

    public static Set<String> patchedClasses() {
        synchronized (PATCHED) {
            return new HashSet<String>(PATCHED);
        }
    }

    @Override
    public byte[] transform(String name, String transformedName, byte[] basicClass) {
        if (basicClass == null) {
            return null;
        }
        String className = transformedName != null ? transformedName : name;
        if (className == null) {
            return basicClass;
        }
        String slash = className.replace('.', '/');
        try {
            if (ENTITY_PLAYER.equals(slash)) {
                return patchEntityPlayer(className, basicClass);
            }
            if (ENTITY_PLAYER_SP.equals(slash)) {
                return patchEntityPlayerSP(className, basicClass);
            }
            if (NET_HANDLER_PLAY_SERVER.equals(slash)) {
                return patchNetHandlerPlayServer(className, basicClass);
            }
        } catch (Throwable t) {
            System.err.println(TAG + "FAILED patching " + className + ": " + t);
            t.printStackTrace();
        }
        return basicClass;
    }

    // ------------------------------------------------------------ EntityPlayer

    private byte[] patchEntityPlayer(String className, byte[] basicClass) {
        ClassNode cn = read(basicClass);
        MethodNode mn = findMethod(cn, "updateRidden", "func_70098_U", "()V");
        if (mn == null) {
            System.out.println(TAG + "WARNING: EntityPlayer.updateRidden/func_70098_U ()V not found");
            return basicClass;
        }
        if (countCalls(mn, HOOKS, DISMOUNT_HOOK, DISMOUNT_DESC) > 0) {
            PATCHED.add("net.minecraft.entity.player.EntityPlayer");
            return basicClass;
        }
        int replaced = 0;
        for (AbstractInsnNode node = mn.instructions.getFirst(); node != null; node = node.getNext()) {
            if (!(node instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) node;
            if (call.getOpcode() == Opcodes.INVOKEVIRTUAL
                    && "()Z".equals(call.desc)
                    && ("isSneaking".equals(call.name) || "func_70093_af".equals(call.name))
                    && ("net/minecraft/entity/player/EntityPlayer".equals(call.owner)
                    || "net/minecraft/entity/Entity".equals(call.owner))) {
                // Stack before: [this]; stack after invokestatic(EntityPlayer)Z: [boolean] - identical.
                mn.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, DISMOUNT_HOOK,
                        DISMOUNT_DESC, false));
                replaced++;
            }
        }
        if (replaced == 0) {
            System.out.println(TAG + "WARNING: EntityPlayer." + mn.name + " has no isSneaking()/func_70093_af() call to replace");
            return basicClass;
        }
        PATCHED.add("net.minecraft.entity.player.EntityPlayer");
        System.out.println(TAG + "patched EntityPlayer." + mn.name + " (" + className + "): "
                + replaced + " sneak-dismount call(s) routed through " + DISMOUNT_HOOK);
        return write(cn);
    }

    // --------------------------------------------------------- EntityPlayerSP

    private byte[] patchEntityPlayerSP(String className, byte[] basicClass) {
        ClassNode cn = read(basicClass);
        MethodNode mn = findMethod(cn, "isSneaking", "func_70093_af", "()Z");
        if (mn == null) {
            System.out.println(TAG + "WARNING: EntityPlayerSP.isSneaking/func_70093_af ()Z not found");
            return basicClass;
        }
        if (countCalls(mn, HOOKS, CROUCH_HOOK, CROUCH_DESC) > 0) {
            PATCHED.add("net.minecraft.client.entity.EntityPlayerSP");
            return basicClass;
        }

        // Prepend:
        //   if (VehicleCoreHooks.hidesSneakWhileRiding(this)) return false;
        //   <original body>
        // The branch target at the original body needs an explicit F_SAME frame because the
        // class is written WITHOUT COMPUTE_FRAMES (existing frames are preserved).
        LabelNode original = new LabelNode();
        InsnList prefix = new InsnList();
        prefix.add(new VarInsnNode(Opcodes.ALOAD, 0));
        prefix.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, CROUCH_HOOK, CROUCH_DESC, false));
        prefix.add(new JumpInsnNode(Opcodes.IFEQ, original));
        prefix.add(new InsnNode(Opcodes.ICONST_0));
        prefix.add(new InsnNode(Opcodes.IRETURN));
        prefix.add(original);
        prefix.add(new FrameNode(Opcodes.F_SAME, 0, null, 0, null));
        mn.instructions.insert(prefix);

        PATCHED.add("net.minecraft.client.entity.EntityPlayerSP");
        System.out.println(TAG + "patched EntityPlayerSP." + mn.name + " (" + className
                + "): early return false via " + CROUCH_HOOK + " while riding a vehicle");
        return write(cn);
    }

    // ------------------------------------------------------ NetHandlerPlayServer

    private byte[] patchNetHandlerPlayServer(String className, byte[] basicClass) {
        ClassNode cn = read(basicClass);
        MethodNode mn = findMethod(cn, VEHICLE_MOVE_MCP, VEHICLE_MOVE_SRG, VEHICLE_MOVE_PACKET_DESC);
        if (mn == null) {
            System.out.println(TAG + "WARNING: NetHandlerPlayServer.processVehicleMove/func_184338_a "
                    + VEHICLE_MOVE_PACKET_DESC + " not found");
            return basicClass;
        }
        if (countCalls(mn, HOOKS, VEHICLE_MOVE_HOOK, VEHICLE_MOVE_DESC) > 0) {
            PATCHED.add(NET_HANDLER_PLAY_SERVER_DOTTED);
            return basicClass;
        }
        // Locate the last vanilla pilot guard:
        //   if (entity != this.lowestRiddenEnt) goto return;
        // Inserting right after it keeps packet-invalid disconnect checks and all three guards
        // (entity != player, controllingPassenger == player, entity == lowestRiddenEnt) intact.
        AbstractInsnNode guardJump = null;
        for (AbstractInsnNode node = mn.instructions.getFirst(); node != null; node = node.getNext()) {
            if (!(node instanceof FieldInsnNode)) {
                continue;
            }
            FieldInsnNode field = (FieldInsnNode) node;
            if (!NET_HANDLER_PLAY_SERVER.equals(field.owner)) {
                continue;
            }
            if (!LOWEST_RIDDEN_ENT_MCP.equals(field.name) && !LOWEST_RIDDEN_ENT_SRG.equals(field.name)) {
                continue;
            }
            AbstractInsnNode next = nextReal(node);
            if (next instanceof JumpInsnNode) {
                guardJump = next;
                break;
            }
        }
        if (guardJump == null) {
            System.out.println(TAG + "WARNING: NetHandlerPlayServer." + mn.name
                    + " has no lowestRiddenEnt guard to anchor the trusted vehicle hook");
            return basicClass;
        }
        LabelNode continueLabel = new LabelNode();
        InsnList inject = new InsnList();
        inject.add(new VarInsnNode(Opcodes.ALOAD, 2));
        inject.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, VEHICLE_ENTITY_HOOK,
                VEHICLE_ENTITY_DESC, false));
        inject.add(new JumpInsnNode(Opcodes.IFEQ, continueLabel));
        inject.add(new VarInsnNode(Opcodes.ALOAD, 0));
        inject.add(new VarInsnNode(Opcodes.ALOAD, 1));
        inject.add(new VarInsnNode(Opcodes.ALOAD, 2));
        inject.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, VEHICLE_MOVE_HOOK,
                VEHICLE_MOVE_DESC, false));
        inject.add(new InsnNode(Opcodes.RETURN));
        inject.add(continueLabel);
        // Explicit stack map frame for the original continuation (locals: this, packet, entity).
        inject.add(new FrameNode(Opcodes.F_FULL, 3, new Object[]{
                NET_HANDLER_PLAY_SERVER, "net/minecraft/network/play/client/CPacketVehicleMove",
                "net/minecraft/entity/Entity"}, 0, new Object[0]));
        mn.instructions.insert(guardJump, inject);

        PATCHED.add(NET_HANDLER_PLAY_SERVER_DOTTED);
        System.out.println(TAG + "patched NetHandlerPlayServer." + mn.name + " (" + className
                + "): player-piloted vehicle movement routed through " + VEHICLE_MOVE_HOOK
                + " (no SPacketMoveVehicle snap after chunk-generation stalls)");
        return write(cn);
    }

    // ---------------------------------------------------------------- helpers

    private static ClassNode read(byte[] bytes) {
        ClassNode cn = new ClassNode(Opcodes.ASM5);
        new ClassReader(bytes).accept(cn, 0);
        return cn;
    }

    private static byte[] write(ClassNode cn) {
        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        cn.accept(cw);
        return cw.toByteArray();
    }

    private static MethodNode findMethod(ClassNode cn, String mcp, String srg, String desc) {
        for (MethodNode mn : cn.methods) {
            if (desc.equals(mn.desc) && (mcp.equals(mn.name) || srg.equals(mn.name))) {
                return mn;
            }
        }
        return null;
    }

    private static AbstractInsnNode nextReal(AbstractInsnNode node) {
        for (AbstractInsnNode n = node == null ? null : node.getNext(); n != null; n = n.getNext()) {
            if (n.getOpcode() >= 0) {
                return n;
            }
        }
        return null;
    }

    private static int countCalls(MethodNode mn, String owner, String name, String desc) {
        int count = 0;
        for (AbstractInsnNode node = mn.instructions.getFirst(); node != null; node = node.getNext()) {
            if (node instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) node;
                if (call.owner.equals(owner) && call.name.equals(name) && call.desc.equals(desc)) {
                    count++;
                }
            }
        }
        return count;
    }
}
