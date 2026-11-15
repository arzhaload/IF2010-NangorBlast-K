package bomb;

public enum BombType {
    NORMAL('o'),
    PUMPED('O'),
    REMOTE('@');

    private final char symbol;

    BombType(char symbol) {
        this.symbol = symbol;
    }

    public char getSymbol() {
        return symbol;
    }
}
