package multibox;

public record Sections(int low, int high) {
    public int count() { return (high>>4)-(low>>4)+1; }
    public int first(int index) { return Math.max(low,(low & ~15)+16*index); }
    public int last(int index) { return Math.min(high,first(index)|15); }
}
