package immersive_aircraft;

import immersive_aircraft.core.ImmersiveAircraftTransformer;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.BasicValue;
import org.objectweb.asm.tree.analysis.BasicVerifier;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Drives the ASM coremod transformer against synthetic class files shaped like the two
 * 1.12.2 sneak-dismount targets (both MCP and SRG member names) and against the REAL
 * Minecraft classes from the Gradle compile classpath.
 *
 * <p>The hooks port upstream PlayerEntityMixin.wantsToStopRiding (EntityPlayer.updateRidden
 * must not dismount a vehicle rider when sneak is held) and ClientPlayerEntityMixin
 * .isCrouching (EntityPlayerSP.isSneaking must report false while riding a vehicle).</p>
 */
class CoremodTransformerTest {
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
    private static final String VEHICLE_MOVE_PACKET_DESC = "(Lnet/minecraft/network/play/client/CPacketVehicleMove;)V";

    private final ImmersiveAircraftTransformer transformer = new ImmersiveAircraftTransformer();

    // ------------------------------------------------------ EntityPlayer (MCP + SRG)

    @Test
    void entityPlayerUpdateRiddenPatchedWithMcpNames() throws Exception {
        byte[] out = transformer.transform("net.minecraft.entity.player.EntityPlayer",
                "net.minecraft.entity.player.EntityPlayer",
                fakeEntityPlayer("updateRidden", "isSneaking"));
        assertEntityPlayerPatched(out, "updateRidden");
        assertTrue(ImmersiveAircraftTransformer.wasPatched("net.minecraft.entity.player.EntityPlayer"));
    }

    @Test
    void entityPlayerUpdateRiddenPatchedWithSrgNames() throws Exception {
        byte[] out = transformer.transform("net.minecraft.entity.player.EntityPlayer",
                "net.minecraft.entity.player.EntityPlayer",
                fakeEntityPlayer("func_70098_U", "func_70093_af"));
        assertEntityPlayerPatched(out, "func_70098_U");
    }

    private void assertEntityPlayerPatched(byte[] out, String updateRiddenName) throws Exception {
        ClassNode cn = parse(out);
        MethodNode updateRidden = find(cn, updateRiddenName, "()V");
        assertNotNull(updateRidden, "updateRidden method must keep its original (MCP or SRG) name");
        assertEquals(1, countCalls(updateRidden, HOOKS, DISMOUNT_HOOK, DISMOUNT_DESC),
                "the isSneaking() dismount guard must be replaced by the vehicle-aware hook");
        // No vanilla sneak call may remain inside updateRidden
        assertFalse(hasCall(updateRidden, "net/minecraft/entity/player/EntityPlayer", "isSneaking", "()Z"));
        assertFalse(hasCall(updateRidden, "net/minecraft/entity/player/EntityPlayer", "func_70093_af", "()Z"));
        // The rest of the vanilla branch (dismountRidingEntity) must still be there
        assertTrue(hasCall(updateRidden, "net/minecraft/entity/player/EntityPlayer", "dismountRidingEntity", "()V")
                || hasCall(updateRidden, "net/minecraft/entity/player/EntityPlayer", "func_184210_p", "()V"),
                "vanilla dismount call must be preserved for non-vehicle riders");
        verify(cn, updateRidden);
    }

    // -------------------------------------------------- EntityPlayerSP (MCP + SRG)

    @Test
    void entityPlayerSpIsSneakingGetsEarlyReturnMcpNames() throws Exception {
        byte[] out = transformer.transform("net.minecraft.client.entity.EntityPlayerSP",
                "net.minecraft.client.entity.EntityPlayerSP",
                fakeEntityPlayerSP("isSneaking"));
        assertEntityPlayerSpPatched(out, "isSneaking");
    }

    @Test
    void entityPlayerSpIsSneakingGetsEarlyReturnSrgNames() throws Exception {
        byte[] out = transformer.transform("net.minecraft.client.entity.EntityPlayerSP",
                "net.minecraft.client.entity.EntityPlayerSP",
                fakeEntityPlayerSP("func_70093_af"));
        assertEntityPlayerSpPatched(out, "func_70093_af");
    }

    private void assertEntityPlayerSpPatched(byte[] out, String name) throws Exception {
        ClassNode cn = parse(out);
        MethodNode mn = find(cn, name, "()Z");
        assertNotNull(mn, "isSneaking method must keep its original name");
        assertEquals(1, countCalls(mn, HOOKS, CROUCH_HOOK, CROUCH_DESC),
                "isSneaking must start with the vehicle-aware hook");
        assertEquals(2, countReturns(mn, Opcodes.IRETURN), "the original IRETURN plus one early return");

        // Prefix: ALOAD 0; INVOKESTATIC hidesSneakWhileRiding(Object)Z; IFEQ <orig>; ICONST_0; IRETURN; <orig>:
        AbstractInsnNode n = firstReal(mn);
        assertNotNull(n);
        assertEquals(Opcodes.ALOAD, n.getOpcode(), "prefix starts with aload_0");
        MethodInsnNode hook = (MethodInsnNode) nextReal(n);
        assertEquals(Opcodes.INVOKESTATIC, hook.getOpcode());
        assertEquals(HOOKS, hook.owner);
        assertEquals(CROUCH_HOOK, hook.name);
        assertEquals(CROUCH_DESC, hook.desc);
        AbstractInsnNode jump = nextReal(hook);
        assertEquals(Opcodes.IFEQ, jump.getOpcode(), "hook result gates the early return");
        AbstractInsnNode zero = nextReal(jump);
        assertEquals(Opcodes.ICONST_0, zero.getOpcode());
        AbstractInsnNode ret = nextReal(zero);
        assertEquals(Opcodes.IRETURN, ret.getOpcode());

        // The original body keeps its own compiler-generated frames (e.g. F_SAME1 for the
        // int result at the merge label); the inserted branch target needs an F_SAME frame.
        boolean sawSameFrame = false;
        for (AbstractInsnNode node = mn.instructions.getFirst(); node != null; node = node.getNext()) {
            if (node instanceof FrameNode && ((FrameNode) node).type == Opcodes.F_SAME) {
                sawSameFrame = true;
            }
        }
        assertTrue(sawSameFrame, "an F_SAME stack map frame is required for the new branch target");
        verify(cn, mn);

        // Idempotent: transforming the output again must not double-patch.
        byte[] again = transformer.transform("net.minecraft.client.entity.EntityPlayerSP",
                "net.minecraft.client.entity.EntityPlayerSP", out);
        MethodNode againMethod = find(parse(again), name, "()Z");
        assertEquals(1, countCalls(againMethod, HOOKS, CROUCH_HOOK, CROUCH_DESC),
                "second transform must not duplicate the prefix");
    }

    // --------------------------------------- NetHandlerPlayServer.processVehicleMove

    @Test
    void netHandlerPlayServerVehicleMovePatchedWithMcpNames() throws Exception {
        byte[] out = transformer.transform("net.minecraft.network.NetHandlerPlayServer",
                "net.minecraft.network.NetHandlerPlayServer",
                fakeNetHandlerPlayServer("processVehicleMove", "lowestRiddenEnt"));
        assertNetHandlerPlayServerPatched(out, "processVehicleMove");
        assertTrue(ImmersiveAircraftTransformer.wasPatched("net.minecraft.network.NetHandlerPlayServer"));
    }

    @Test
    void netHandlerPlayServerVehicleMovePatchedWithSrgNames() throws Exception {
        byte[] out = transformer.transform("net.minecraft.network.NetHandlerPlayServer",
                "net.minecraft.network.NetHandlerPlayServer",
                fakeNetHandlerPlayServer("func_184338_a", "field_184355_r"));
        assertNetHandlerPlayServerPatched(out, "func_184338_a");
    }

    private void assertNetHandlerPlayServerPatched(byte[] out, String methodName) throws Exception {
        ClassNode cn = parse(out);
        MethodNode mn = find(cn, methodName, VEHICLE_MOVE_PACKET_DESC);
        assertNotNull(mn, "processVehicleMove must keep its original (MCP or SRG) name");
        assertEquals(1, countCalls(mn, HOOKS, VEHICLE_MOVE_HOOK, VEHICLE_MOVE_DESC),
                "player-piloted vehicles must be routed through handleTrustedVehicleMove");
        assertEquals(1, countCalls(mn, HOOKS, VEHICLE_ENTITY_HOOK, VEHICLE_ENTITY_DESC),
                "the trusted-move hook must be gated on our VehicleEntity hierarchy");
        // The hook block ends with RETURN so the vanilla anti-cheat path is skipped only for vehicles.
        assertTrue(countReturns(mn, Opcodes.RETURN) >= 2, "vehicle fast path returns before vanilla anti-cheat");
        boolean sawFullFrame = false;
        for (AbstractInsnNode node = mn.instructions.getFirst(); node != null; node = node.getNext()) {
            if (node instanceof FrameNode && ((FrameNode) node).type == Opcodes.F_FULL
                    && ((FrameNode) node).local != null && ((FrameNode) node).local.size() == 3) {
                sawFullFrame = true;
            }
        }
        assertTrue(sawFullFrame, "the injected branch target needs a full frame with [this, packet, entity]");
        verify(cn, mn);
        // Idempotent: a second transform must not duplicate the injected block.
        byte[] again = transformer.transform("net.minecraft.network.NetHandlerPlayServer",
                "net.minecraft.network.NetHandlerPlayServer", out);
        MethodNode againMethod = find(parse(again), methodName, VEHICLE_MOVE_PACKET_DESC);
        assertEquals(1, countCalls(againMethod, HOOKS, VEHICLE_MOVE_HOOK, VEHICLE_MOVE_DESC));
    }

    @Test
    void patchesRealMinecraftNetHandlerPlayServer() throws Exception {
        String cls = "net.minecraft.network.NetHandlerPlayServer";
        ClassNode cn = parse(transformer.transform(cls, cls, read(cls)));
        MethodNode mn = find(cn, "processVehicleMove", VEHICLE_MOVE_PACKET_DESC);
        assertNotNull(mn, "real NetHandlerPlayServer.processVehicleMove must exist");
        assertEquals(1, countCalls(mn, HOOKS, VEHICLE_MOVE_HOOK, VEHICLE_MOVE_DESC),
                "real processVehicleMove must call " + VEHICLE_MOVE_HOOK + " exactly once");
        verify(cn, mn);
    }

    // ------------------------------------------------------- real 1.12.2 classes

    @Test
    void patchesRealMinecraftEntityPlayer() throws Exception {
        String cls = "net.minecraft.entity.player.EntityPlayer";
        ClassNode cn = parse(transformer.transform(cls, cls, read(cls)));
        MethodNode updateRidden = find(cn, "updateRidden", "()V");
        assertNotNull(updateRidden, "real EntityPlayer.updateRidden must exist");
        assertEquals(1, countCalls(updateRidden, HOOKS, DISMOUNT_HOOK, DISMOUNT_DESC),
                "real EntityPlayer.updateRidden must call " + DISMOUNT_HOOK + " exactly once");
        assertFalse(hasCall(updateRidden, "net/minecraft/entity/player/EntityPlayer", "isSneaking", "()Z"),
                "the vanilla isSneaking() dismount guard must be gone");
        assertTrue(hasCall(updateRidden, "net/minecraft/entity/player/EntityPlayer", "dismountRidingEntity", "()V"),
                "vanilla dismountRidingEntity remains for non-vehicle riders");
        verify(cn, updateRidden);
    }

    @Test
    void patchesRealMinecraftEntityPlayerSP() throws Exception {
        String cls = "net.minecraft.client.entity.EntityPlayerSP";
        ClassNode cn = parse(transformer.transform(cls, cls, read(cls)));
        MethodNode mn = find(cn, "isSneaking", "()Z");
        assertNotNull(mn, "real EntityPlayerSP.isSneaking must exist");
        assertEquals(1, countCalls(mn, HOOKS, CROUCH_HOOK, CROUCH_DESC),
                "real EntityPlayerSP.isSneaking must call " + CROUCH_HOOK + " exactly once");
        boolean sawSameFrame = false;
        for (AbstractInsnNode node = mn.instructions.getFirst(); node != null; node = node.getNext()) {
            if (node instanceof FrameNode && ((FrameNode) node).type == Opcodes.F_SAME) {
                sawSameFrame = true;
            }
        }
        assertTrue(sawSameFrame, "F_SAME frame for the original body entry");
        verify(cn, mn);
    }

    @Test
    void unrelatedClassIsReturnedUntouched() {
        byte[] bytes = emptyClass("net/minecraft/world/SomeOtherClass", "foo", "()V");
        byte[] out = transformer.transform("net.minecraft.world.SomeOtherClass",
                "net.minecraft.world.SomeOtherClass", bytes);
        assertSame(bytes, out);
    }

    // ------------------------------------------------------------- fake classes

    private static byte[] fakeEntityPlayer(String updateRiddenName, String isSneakingName) {
        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_FRAMES);
        cw.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, "net/minecraft/entity/player/EntityPlayer",
                null, "java/lang/Object", null);
        ctor(cw);

        MethodVisitor isSneaking = cw.visitMethod(Opcodes.ACC_PUBLIC, isSneakingName, "()Z", null, null);
        isSneaking.visitCode();
        isSneaking.visitInsn(Opcodes.ICONST_0);
        isSneaking.visitInsn(Opcodes.IRETURN);
        isSneaking.visitMaxs(0, 0);
        isSneaking.visitEnd();

        // Mirrors 1.12.2 EntityPlayer.updateRidden:
        //   if (isSneaking() && isRiding()) { dismountRidingEntity(); setSneaking(false); }
        MethodVisitor mv = cw.visitMethod(Opcodes.ACC_PUBLIC, updateRiddenName, "()V", null, null);
        mv.visitCode();
        Label end = new Label();
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "net/minecraft/entity/player/EntityPlayer",
                isSneakingName, "()Z", false);
        mv.visitJumpInsn(Opcodes.IFEQ, end);
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "net/minecraft/entity/player/EntityPlayer",
                "dismountRidingEntity", "()V", false);
        mv.visitLabel(end);
        mv.visitInsn(Opcodes.RETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
        cw.visitEnd();
        return cw.toByteArray();
    }

    private static byte[] fakeEntityPlayerSP(String isSneakingName) {
        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_FRAMES);
        cw.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, "net/minecraft/client/entity/EntityPlayerSP",
                null, "net/minecraft/entity/player/EntityPlayer", null);
        cw.visitField(Opcodes.ACC_PRIVATE, "sneaking", "Z", null, null).visitEnd();
        cw.visitField(Opcodes.ACC_PRIVATE, "sleeping", "Z", null, null).visitEnd();
        ctor(cw, "net/minecraft/entity/player/EntityPlayer");

        // Mirrors 1.12.2 EntityPlayerSP.isSneaking: return movementInput.sneak && !sleeping;
        MethodVisitor mv = cw.visitMethod(Opcodes.ACC_PUBLIC, isSneakingName, "()Z", null, null);
        mv.visitCode();
        Label no = new Label();
        Label end = new Label();
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitFieldInsn(Opcodes.GETFIELD, "net/minecraft/client/entity/EntityPlayerSP", "sneaking", "Z");
        mv.visitJumpInsn(Opcodes.IFEQ, no);
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitFieldInsn(Opcodes.GETFIELD, "net/minecraft/client/entity/EntityPlayerSP", "sleeping", "Z");
        mv.visitJumpInsn(Opcodes.IFNE, no);
        mv.visitInsn(Opcodes.ICONST_1);
        mv.visitJumpInsn(Opcodes.GOTO, end);
        mv.visitLabel(no);
        mv.visitInsn(Opcodes.ICONST_0);
        mv.visitLabel(end);
        mv.visitInsn(Opcodes.IRETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
        cw.visitEnd();
        return cw.toByteArray();
    }

    private static byte[] fakeNetHandlerPlayServer(String methodName, String lowestRiddenField) {
        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        cw.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, "net/minecraft/network/NetHandlerPlayServer",
                null, "java/lang/Object", null);
        cw.visitField(Opcodes.ACC_PUBLIC, "player", "Lnet/minecraft/entity/player/EntityPlayerMP;", null, null).visitEnd();
        cw.visitField(Opcodes.ACC_PRIVATE, lowestRiddenField, "Lnet/minecraft/entity/Entity;", null, null).visitEnd();
        ctor(cw);

        // Mirrors the three pilot/lowest-vehicle guards in 1.12.2 processVehicleMove:
        //   Entity entity = this.player.getLowestRidingEntity();
        //   if (entity != this.player && entity.getControllingPassenger() == this.player
        //           && entity == this.lowestRiddenEnt) { ... }
        MethodVisitor mv = cw.visitMethod(Opcodes.ACC_PUBLIC, methodName, VEHICLE_MOVE_PACKET_DESC, null, null);
        mv.visitCode();
        Label end = new Label();
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitFieldInsn(Opcodes.GETFIELD, "net/minecraft/network/NetHandlerPlayServer",
                "player", "Lnet/minecraft/entity/player/EntityPlayerMP;");
        mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "net/minecraft/entity/player/EntityPlayerMP",
                "getLowestRidingEntity", "()Lnet/minecraft/entity/Entity;", false);
        mv.visitVarInsn(Opcodes.ASTORE, 2);
        mv.visitVarInsn(Opcodes.ALOAD, 2);
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitFieldInsn(Opcodes.GETFIELD, "net/minecraft/network/NetHandlerPlayServer",
                "player", "Lnet/minecraft/entity/player/EntityPlayerMP;");
        mv.visitJumpInsn(Opcodes.IF_ACMPEQ, end);
        mv.visitVarInsn(Opcodes.ALOAD, 2);
        mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "net/minecraft/entity/Entity",
                "getControllingPassenger", "()Lnet/minecraft/entity/Entity;", false);
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitFieldInsn(Opcodes.GETFIELD, "net/minecraft/network/NetHandlerPlayServer",
                "player", "Lnet/minecraft/entity/player/EntityPlayerMP;");
        mv.visitJumpInsn(Opcodes.IF_ACMPNE, end);
        mv.visitVarInsn(Opcodes.ALOAD, 2);
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitFieldInsn(Opcodes.GETFIELD, "net/minecraft/network/NetHandlerPlayServer",
                lowestRiddenField, "Lnet/minecraft/entity/Entity;");
        mv.visitJumpInsn(Opcodes.IF_ACMPNE, end);
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitFieldInsn(Opcodes.GETFIELD, "net/minecraft/network/NetHandlerPlayServer",
                "player", "Lnet/minecraft/entity/player/EntityPlayerMP;");
        mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "net/minecraft/entity/player/EntityPlayerMP",
                "getServerWorld", "()Lnet/minecraft/world/WorldServer;", false);
        mv.visitInsn(Opcodes.POP);
        mv.visitLabel(end);
        mv.visitFrame(Opcodes.F_FULL, 3, new Object[]{
                "net/minecraft/network/NetHandlerPlayServer",
                "net/minecraft/network/play/client/CPacketVehicleMove",
                "net/minecraft/entity/Entity"}, 0, new Object[0]);
        mv.visitInsn(Opcodes.RETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
        cw.visitEnd();
        return cw.toByteArray();
    }

    private static void ctor(ClassWriter cw) {
        ctor(cw, "java/lang/Object");
    }

    private static void ctor(ClassWriter cw, String superInternalName) {
        MethodVisitor init = cw.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
        init.visitCode();
        init.visitVarInsn(Opcodes.ALOAD, 0);
        init.visitMethodInsn(Opcodes.INVOKESPECIAL, superInternalName, "<init>", "()V", false);
        init.visitInsn(Opcodes.RETURN);
        init.visitMaxs(0, 0);
        init.visitEnd();
    }

    private static byte[] emptyClass(String internalName, String methodName, String desc) {
        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        cw.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, internalName, null, "java/lang/Object", null);
        ctor(cw);
        MethodVisitor mv = cw.visitMethod(Opcodes.ACC_PUBLIC, methodName, desc, null, null);
        mv.visitCode();
        mv.visitInsn(Opcodes.RETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
        cw.visitEnd();
        return cw.toByteArray();
    }

    // ---------------------------------------------------------------- helpers

    private static byte[] read(String className) throws Exception {
        String resource = "/" + className.replace('.', '/') + ".class";
        InputStream in = CoremodTransformerTest.class.getResourceAsStream(resource);
        assertNotNull(in, "classpath resource " + resource + " (is the Minecraft dependency on the test classpath?)");
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int count;
            while ((count = in.read(buffer)) >= 0) {
                out.write(buffer, 0, count);
            }
            return out.toByteArray();
        } finally {
            in.close();
        }
    }

    private static ClassNode parse(byte[] bytes) {
        ClassNode cn = new ClassNode();
        new ClassReader(bytes).accept(cn, 0);
        return cn;
    }

    private static MethodNode find(ClassNode cn, String name, String desc) {
        for (MethodNode mn : cn.methods) {
            if (mn.name.equals(name) && mn.desc.equals(desc)) {
                return mn;
            }
        }
        return null;
    }

    private static AbstractInsnNode firstReal(MethodNode mn) {
        AbstractInsnNode cur = mn.instructions.getFirst();
        while (cur != null && cur.getOpcode() < 0) {
            cur = cur.getNext();
        }
        return cur;
    }

    private static AbstractInsnNode nextReal(AbstractInsnNode node) {
        AbstractInsnNode cur = node == null ? null : node.getNext();
        while (cur != null && cur.getOpcode() < 0) {
            cur = cur.getNext();
        }
        return cur;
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

    private static boolean hasCall(MethodNode mn, String owner, String name, String desc) {
        return countCalls(mn, owner, name, desc) > 0;
    }

    private static int countReturns(MethodNode mn, int opcode) {
        int count = 0;
        for (AbstractInsnNode node = mn.instructions.getFirst(); node != null; node = node.getNext()) {
            if (node.getOpcode() == opcode) {
                count++;
            }
        }
        return count;
    }

    private static void verify(ClassNode cn, MethodNode mn) throws Exception {
        Analyzer<BasicValue> analyzer = new Analyzer<BasicValue>(new BasicVerifier());
        analyzer.analyze(cn.name, mn);
    }
}
