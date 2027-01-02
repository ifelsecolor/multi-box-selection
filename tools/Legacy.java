import java.nio.file.*;
import java.util.*;
import org.objectweb.asm.*;
import org.objectweb.asm.commons.*;

final class Legacy extends Remapper {
    private static final Map<String, Integer> TYPES = Map.ofEntries(
        Map.entry("com/mojang/blaze3d/platform/NativeImage", 1011),
        Map.entry("com/mojang/blaze3d/platform/Window", 1041),
        Map.entry("net/minecraft/client/Minecraft", 310),
        Map.entry("net/minecraft/client/multiplayer/ClientLevel", 638),
        Map.entry("net/minecraft/client/player/LocalPlayer", 746),
        Map.entry("net/minecraft/client/renderer/culling/Frustum", 4604),
        Map.entry("net/minecraft/core/BlockPos", 2338),
        Map.entry("net/minecraft/core/Position", 2374),
        Map.entry("net/minecraft/core/Vec3i", 2382),
        Map.entry("net/minecraft/nbt/CompoundTag", 2487),
        Map.entry("net/minecraft/nbt/NbtIo", 2507),
        Map.entry("net/minecraft/network/chat/Component", 2561),
        Map.entry("net/minecraft/world/level/block/state/BlockState", 2680),
        Map.entry("net/minecraft/world/level/Level", 1937),
        Map.entry("net/minecraft/world/phys/AABB", 238),
        Map.entry("net/minecraft/world/phys/Vec3", 243));

    private Legacy() { super(Opcodes.ASM9); }

    @Override public String map(String type) {
        if (type.startsWith("multibox/mixin/")) return type.replace("multibox/mixin/", "multibox/mixin/legacy/");
        if (type.startsWith("multibox/")) return type.replace("multibox/", "multibox/legacy/");
        if (TYPES.containsKey(type)) return "net/minecraft/class_" + TYPES.get(type);
        if (type.startsWith("net/minecraft/") || type.startsWith("com/mojang/blaze3d/")) throw new IllegalArgumentException(type);
        return type;
    }

    @Override public String mapFieldName(String owner, String name, String desc) {
        if (!TYPES.containsKey(owner)) return name;
        return switch (name) {
            case "level" -> "field_1687";
            case "player" -> "field_1724";
            default -> throw new IllegalArgumentException(owner + "." + name);
        };
    }

    @Override public String mapMethodName(String owner, String name, String desc) {
        if (!TYPES.containsKey(owner) || Set.of("<init>", "close", "getString").contains(name)) return name;
        int id = switch (name) {
            case "getInstance" -> 1551;
            case "getWindow" -> 22683;
            case "getWidth" -> 4480;
            case "getHeight" -> 31605;
            case "getMinY" -> 31607;
            case "getName" -> 5477;
            case "isVisible" -> 23093;
            case "asLong" -> desc.equals("()J") ? 10063 : 10064;
            case "containing" -> 49638;
            case "getX" -> 10263;
            case "getY" -> 10264;
            case "getZ" -> 10260;
            case "immutable" -> 10062;
            case "multiply" -> 35830;
            case "of" -> 10092;
            case "offset" -> desc.startsWith("(III)") ? 10069 : 10081;
            case "subtract" -> 10059;
            case "copy" -> 10553;
            case "write" -> 10628;
            case "isAir" -> 26215;
            case "inflate" -> 1014;
            case "atLowerCornerOf" -> 24954;
            case "scale" -> 1021;
            case "x" -> 10216;
            case "z" -> 10215;
            default -> throw new IllegalArgumentException(owner + "." + name + desc);
        };
        return "method_" + id;
    }

    @Override public Object mapValue(Object value) {
        if (value instanceof String text) {
            if (text.equals("runTick")) return "method_1523";
            if (text.startsWith("Lcom/moulberry/") && text.contains(";")) {
                int split = text.indexOf('(');
                if (split >= 0) return text.substring(0, split) + mapMethodDesc(text.substring(split));
            }
        }
        return super.mapValue(value);
    }

    public static void main(String[] args) throws Exception {
        Path root = Path.of(args[0]);
        var mapper = new Legacy();
        try (var files = Files.walk(root)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".class")).toList()) {
                var reader = new ClassReader(Files.readAllBytes(file));
                if (reader.getClassName().equals("multibox/Gate")) continue;
                var writer = new ClassWriter(0);
                reader.accept(new ClassRemapper(writer, mapper), 0);
                Path output = root.resolve(mapper.map(reader.getClassName()) + ".class");
                Files.createDirectories(output.getParent());
                Files.write(output, writer.toByteArray());
            }
        }
    }
}
