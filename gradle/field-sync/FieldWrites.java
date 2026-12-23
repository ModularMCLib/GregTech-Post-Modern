import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.MethodInsnNode;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

import static org.objectweb.asm.Opcodes.*;

/** Build-only. Rewrite writes, including Lombok setters and accesses through a subclass, on the copied classes. */
public final class FieldWrites {
    private static final String SYNC = "com/modularmc/gtpm/api/sync_system/";
    private static final String MANAGED = SYNC + "managed/ISyncManaged";
    private static final String ANNOTATIONS = "L" + SYNC + "annotations/";
    private final Map<String, ClassNode> classes = new HashMap<>();

    public static void main(String[] args) throws IOException {
        new FieldWrites().instrument(Path.of(args[0]));
    }

    private void instrument(Path root) throws IOException {
        try (var files = Files.walk(root)) {
            for (var file : files.filter(p -> p.toString().endsWith(".class")).toList()) {
                var node = new ClassNode();
                new ClassReader(Files.readAllBytes(file)).accept(node, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG);
                classes.put(node.name, node);
            }
        }
        for (var type : classes.values()) {
            var file = root.resolve(type.name + ".class");
            var reader = new ClassReader(Files.readAllBytes(file));
            var code = new ClassNode();
            reader.accept(code, 0);
            boolean changed = false;
            for (var method : code.methods) {
                for (var insn : method.instructions) {
                    if (!(insn instanceof FieldInsnNode store) || store.getOpcode() != PUTFIELD) continue;
                    if (method.name.equals("<init>") && store.owner.equals(type.name)) continue;
                    var owner = declaration(store);
                    if (owner == null) continue;
                    method.instructions.set(store, new MethodInsnNode(INVOKESTATIC, owner, "gtpm$write$" + store.name,
                            "(L" + owner + ";" + store.desc + ")V", false));
                    changed = true;
                }
            }
            if (managed(type.name)) {
                for (var field : type.fields) {
                    if (!tracked(field)) continue;
                    addWriter(code, field);
                    changed = true;
                }
            }
            if (changed) {
                var writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
                code.accept(writer);
                Files.write(file, writer.toByteArray());
            }
        }
    }

    private boolean managed(String name) {
        if (MANAGED.equals(name)) return true;
        var type = classes.get(name);
        if (type == null) return false;
        for (var it : type.interfaces) if (managed(it)) return true;
        return managed(type.superName);
    }

    private String declaration(FieldInsnNode write) {
        for (var type = classes.get(write.owner); type != null; type = classes.get(type.superName)) {
            for (var field : type.fields) {
                if (field.name.equals(write.name) && field.desc.equals(write.desc)) {
                    return tracked(field) && managed(type.name) ? type.name : null;
                }
            }
        }
        return null;
    }

    private static boolean has(FieldNode field, String annotation) {
        if (field.visibleAnnotations == null) return false;
        String descriptor = ANNOTATIONS + annotation + ";";
        return field.visibleAnnotations.stream().anyMatch(a -> a.desc.equals(descriptor));
    }

    private static boolean sync(FieldNode field) {
        return has(field, "SyncToClient") || has(field, "SyncBoth");
    }

    private static boolean tracked(FieldNode field) {
        return (field.access & (ACC_FINAL | ACC_STATIC)) == 0 && (sync(field) || has(field, "SaveField"));
    }

    private static void addWriter(ClassNode owner, FieldNode field) {
        var type = Type.getType(field.desc);
        var method = owner.visitMethod(ACC_PUBLIC | ACC_STATIC | ACC_SYNTHETIC, "gtpm$write$" + field.name,
                "(L" + owner.name + ";" + field.desc + ")V", null, null);
        method.visitCode();
        // Keep the old value on the stack. Even equal assignments must preserve the original store.
        method.visitVarInsn(ALOAD, 0);
        method.visitFieldInsn(GETFIELD, owner.name, field.name, field.desc);
        method.visitVarInsn(ALOAD, 0);
        method.visitVarInsn(type.getOpcode(ILOAD), 1);
        method.visitFieldInsn(PUTFIELD, owner.name, field.name, field.desc);
        normalize(method, type);
        method.visitVarInsn(type.getOpcode(ILOAD), 1);
        normalize(method, type);
        var done = new Label();
        switch (type.getSort()) {
            case Type.OBJECT, Type.ARRAY -> method.visitJumpInsn(IF_ACMPEQ, done);
            case Type.LONG, Type.DOUBLE -> {
                method.visitInsn(LCMP);
                method.visitJumpInsn(IFEQ, done);
            }
            default -> method.visitJumpInsn(IF_ICMPEQ, done);
        }
        method.visitVarInsn(ALOAD, 0);
        method.visitInsn(sync(field) ? ICONST_1 : ICONST_0);
        method.visitInsn(has(field, "SaveField") ? ICONST_1 : ICONST_0);
        method.visitMethodInsn(INVOKEINTERFACE, MANAGED, "onFieldWrite", "(ZZ)V", true);
        method.visitLabel(done);
        method.visitFrame(F_SAME, 0, null, 0, null);
        method.visitInsn(RETURN);
        method.visitMaxs(0, 0);
        method.visitEnd();
    }

    private static void normalize(MethodVisitor method, Type type) {
        if (type.getSort() == Type.FLOAT) {
            method.visitMethodInsn(INVOKESTATIC, "java/lang/Float", "floatToRawIntBits", "(F)I", false);
        } else if (type.getSort() == Type.DOUBLE) {
            method.visitMethodInsn(INVOKESTATIC, "java/lang/Double", "doubleToRawLongBits", "(D)J", false);
        }
    }
}
