package multibox;

import com.moulberry.axiom.editor.ImGuiHelper;
import imgui.moulberry92.ImGui;

public final class Performance {
    private static final int[] quality = {2}, speed = {1}, distance = {16};
    private static final int[] pixels = {768,384,192,96};
    private static final String[] labels = {"768 x 768 px", "384 x 384 px", "192 x 192 px", "96 x 96 px"};
    private static final String[] modes = {"Eco", "Balanced", "Turbo"};
    private static final int[] display = {0};
    private static final String[] views = {"Auto", "Full", "Outlines", "Bounds"};
    private static boolean hide = true;
    private static boolean skip;

    static void tip(String text) {
        if (ImGui.isItemHovered()) ImGui.setTooltip(text);
    }

    public static void options() {
        if (!ImGui.collapsingHeader("Performance##multibox")) return;
        Optimization.options();
        ImGuiHelper.combo("Display##multibox",display,views);
        tip("Auto chooses for you. Full shows selected blocks after Enter.\nOutlines shows each box. Bounds shows one outer frame.");
        ImGuiHelper.combo("Speed##multibox",speed,modes);
        tip("Eco keeps the game smoother. Turbo saves faster but may cause lag.\nUse Balanced if unsure.");
        ImGuiHelper.combo("Picture##multibox",quality,labels);
        tip("Larger pictures give smoother edges but take longer to make.\nAxiom saves the preview at 96 x 96 px. Blocks stay the same.");
        ImGuiHelper.inputInt("Chunks##multibox",distance);
        distance[0] = Math.max(0,distance[0]);
        tip("How far to draw box outlines around the camera.\n1 chunk = 16 blocks. 0 = unlimited. All boxes still export.");
        if (ImGui.checkbox("Hide Grid on Save",hide)) hide=!hide;
        tip("Hide the grid while saving to reduce lag. It comes back when done.");
        if (ImGui.checkbox("Skip Empty Box",skip)) skip=!skip;
        tip("Do not save a file if the box contains only air.\nTurn off to keep empty boxes.");
    }

    static boolean fullOverride() { return display[0]==1 && Transfer.confirmed()!=null; }
    static boolean lightweight(Grid grid) {
        return display[0]>=2 || (display[0]==0 && (grid.large() || grid.blocks()>=65536 && Optimization.strength(grid.blocks())==4)
            && Optimization.strength(Math.max(grid.blocks(),grid.count()>512 ? 100000L : 0))>=2);
    }
    static boolean boundsOnly(Grid grid) {
        return display[0]==3 || (display[0]==0 && grid.blocks()>=65536 && Optimization.strength(grid.blocks())==4);
    }
    static int pixels() { return pixels[quality[0]]; }
    static boolean skipAir() { return skip; }
    static int chunks() { return distance[0]; }
    static boolean hidden() { return hide && Batch.busy(); }
    static int slots() { return 1 << speed[0]; }
    static long budget() { return switch(speed[0]) { case 0 -> 1500000L; case 1 -> 4500000L; default -> 10500000L; }; }
}
