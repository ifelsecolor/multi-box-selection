package multibox;

public record Grid(Axis east, Axis up, Axis south) {
    public record Axis(int origin, int cell, int step, int count) {
        public static Axis of(int first, int last, int size, int gap) {
            int pitch = Math.addExact(size, gap);
            if (size < 1 || gap < 0) throw new IllegalArgumentException();
            long length = Math.abs((long)first - last) + 1;
            return new Axis(Math.min(first,last), size, pitch, Math.toIntExact((length + gap) / pitch));
        }
        public static Axis aligned(int first, int last, int size, int gap, int anchor) {
            if (size == 0) {
                int length = Math.toIntExact(Math.abs((long)last-first)+1);
                return new Axis(Math.min(first,last),length,length,1);
            }
            Axis full = of(first,last,size,gap);
            int cells = Math.max(1,full.count);
            long slack = Math.abs((long)last-first)+1-size-(long)(cells-1)*full.step;
            int shift = Math.toIntExact(switch (anchor) {
                case 0 -> 0L;
                case 1 -> Math.floorDiv(slack,2);
                case 2 -> slack;
                default -> throw new IllegalArgumentException("Invalid alignment");
            });
            return new Axis(Math.addExact(full.origin,shift),size,full.step,cells);
        }
        public int start(int index) { return origin + step * index; }
        public Axis nearbyChunks(double camera, int chunks) {
            if (chunks == 0) return this;
            long center = (long)Math.floor(camera/16);
            long min = (center-chunks)*16;
            long max = (center+chunks)*16+15;
            long first = Math.max(0,Math.ceilDiv(min-origin-cell+1,step));
            long last = Math.min(count-1,Math.floorDiv(max-origin,step));
            if (last < first) return new Axis(origin,cell,step,0);
            return new Axis(start((int)first),cell,step,(int)(last-first+1));
        }
        public Axis fit(int low,int high) {
            long lastOrigin = (long)high-cell+1-(long)(count-1)*step;
            if (lastOrigin<low) return this;
            return new Axis(Math.clamp(origin,low,(int)lastOrigin),cell,step,count);
        }
        public int index(int pos) {
            int delta = pos - origin;
            return delta < 0 || delta / step >= count || delta % step >= cell ? -1 : delta / step;
        }
    }
    public long count() { return (long)east.count * south.count * up.count; }
    public boolean large() { return count() > 512 || blocks() >= 1000000; }
    public long blocks() { return (long)((double)count()*east.cell*up.cell*south.cell); }
    public boolean usable() {
        return count() > 0;
    }
    public int colorIndex(long index) {
        long row = index / east.count;
        return (int)((index % east.count + 2*(row % south.count) + 3*(row / south.count)) % 6);
    }
    public long index(int xx, int yy, int zz) {
        int col = east.index(xx), row = south.index(zz), layer = up.index(yy);
        return Math.min(col, Math.min(row,layer)) < 0 ? -1 : ((long)layer * south.count + row) * east.count + col;
    }
    public int left(long index) { return east.start((int)(index % east.count)); }
    public int bottom(long index) { return up.start((int)(index / east.count / south.count)); }
    public int back(long index) { return south.start((int)(index / east.count % south.count)); }
    public String exportName(String pattern, long index, long number) {
        String box = Long.toString(index+1);
        return pattern.replace("{number}",Long.toString(number)).replace("{box}",box).replace("{cell}",box)
            .replace("{x}",Integer.toString(left(index))).replace("{y}",Integer.toString(bottom(index)))
            .replace("{z}",Integer.toString(back(index)));
    }
    public boolean contiguous() {
        return east.step==east.cell && up.step==up.cell && south.step==south.cell;
    }
}
