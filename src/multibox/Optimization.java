package multibox;

import com.moulberry.axiom.clipboard.*;
import com.moulberry.axiom.editor.ImGuiHelper;
import com.moulberry.axiom.render.AxiomWorldRenderContext;
import com.moulberry.axiom.render.renderable.*;
import imgui.moulberry92.ImGui;
import java.io.IOException;
import java.nio.file.*;
import java.util.Arrays;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.phys.AABB;

public final class Optimization {
    private static final String[] names={"Auto","Light","Balanced","High","Ultra","Off"};
    private static final int[] level={0};
    private static final Path config=FabricLoader.getInstance().getConfigDir().resolve("multibox-selection.txt");
    private static boolean enabled;
    private static RenderableBoundingBox frame;

    static {
        try {
            if (Files.exists(config)) {
                String saved=Files.readString(config).trim();
                int index=Arrays.asList(names).indexOf(saved.replaceFirst("^off:",""));
                if (index>=0) {
                    level[0]=index;
                    enabled=!saved.startsWith("off:");
                }
            }
        } catch (IOException failure) { System.err.println(failure); }
    }

    static void options() {
        int[] choice={enabled ? level[0] : names.length-1};
        boolean changed=ImGuiHelper.combo("Optimize##multibox",choice,names);
        Performance.tip("Auto adjusts to the selection size. Light keeps more detail.\nHigh and Ultra simplify large selections and split big copies.\nOff uses normal Axiom selection and copy.");
        if (changed) {
            enabled=choice[0]!=names.length-1;
            if (enabled) level[0]=choice[0];
            else reset();
            try {
                Files.writeString(config,(enabled ? "" : "off:")+names[level[0]]);
            } catch (IOException failure) { System.err.println(failure); }
        }
    }

    static boolean enabled() { return enabled; }
    static int strength(long count) {
        if (!enabled) return 0;
        if (level[0]!=0) return level[0];
        return count>=16000000 ? 4 : count>=1000000 ? 3 : count>=100000 ? 2 : 1;
    }

    private static boolean simplify(long count) {
        return switch(strength(count)) {
            case 2 -> count>=4000000;
            case 3 -> count>=1000000;
            case 4 -> count>=65536;
            default -> false;
        };
    }

    public static void status() {
        if (enabled && Selection.shouldRenderSelection() && Selection.getSelectionBuffer() instanceof SelectionBuffer.Set
            && simplify(Selection.selectedBlockCount()) && !Performance.fullOverride()) {
            ImGui.textUnformatted("Bounds only - Light shows mask");
        }
        SlicedCopy.controls();
    }

    public static void reset() {
        if (frame!=null) frame.close();
        frame=null;
    }

    public static boolean render(AxiomWorldRenderContext context) {
        if (!enabled || !Selection.shouldRenderSelection() || Performance.fullOverride()) return false;
        var buffer=Selection.getSelectionBuffer();
        if (buffer.isEmpty()) return false;
        var min=buffer.min();
        var max=buffer.max();
        if (min==null || max==null) return false;
        if (context.frustum()!=null && !context.frustum().isVisible(new AABB(min.getX(),min.getY(),min.getZ(),
                max.getX()+1.0,max.getY()+1.0,max.getZ()+1.0).inflate(0.1))) return true;
        if (!simplify(buffer.size())) return false;
        if (buffer instanceof SelectionBuffer.AABB) buffer.render(context,true);
        else {
            if (frame==null) frame=new RenderableBoundingBox();
            frame.render(context,BoundingBoxStyle.SELECTED_OUTLINE,min.getX(),min.getY(),min.getZ(),max.getX(),max.getY(),max.getZ());
        }
        return true;
    }
}
