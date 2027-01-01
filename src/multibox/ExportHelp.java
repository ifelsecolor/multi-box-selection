package multibox;

import com.moulberry.axiom.mask.MaskElement;
import com.moulberry.axiom.mask.elements.ConstantMaskElement;
import imgui.moulberry92.ImGui;

public final class ExportHelp {
    public static void draw(MaskElement mask) {
        String[] lines = {
            "Multi Box | Name parameters",
            "{number}  Export # from 1",
            "Required in Name and file name",
            "{box}     Box # before skips",
            "{x}       Minimum world X",
            "{y}       Minimum world Y",
            "{z}       Minimum world Z",
            "Example: tree_{number}_{x}",
            "Result:  tree_1_-32.bp",
            mask instanceof ConstantMaskElement ? "Tool Mask: off" : "Tool Mask: active"
        };
        float gap = ImGui.getFontSize(), row = gap * 1.5f;
        float width = 0;
        for (String line : lines) width = Math.max(width,ImGui.calcTextSizeX(line));
        width += 2*gap;
        float height = row*lines.length + gap;
        var view = ImGui.getMainViewport();
        float left = ImGui.getWindowPosX()+ImGui.getWindowWidth()+gap;
        float top = Math.max(view.getPosY(),Math.min(ImGui.getWindowPosY(),view.getPosY()+view.getSizeY()-height));
        if (left+width > view.getPosX()+view.getSizeX()) left = ImGui.getWindowPosX()-gap-width;
        if (left < view.getPosX() || height > view.getSizeY()) {
            if (ImGui.collapsingHeader("Multi Box | Name parameters"))
                for (int index=1; index<lines.length; index++) ImGui.textUnformatted(lines[index]);
            return;
        }
        var draw = ImGui.getForegroundDrawList();
        draw.addRectFilled(left,top,left+width,top+height,0xf5222020);
        draw.addRectFilled(left,top,left+width,top+row,0xff78482c);
        for (int index=0; index<lines.length; index++)
            draw.addText(left+gap,top+gap*0.25f+index*row,index==2 ? 0xff85ccff : 0xffffffff,lines[index]);
    }
}
