package demo;

public class CoverageDemo {
    public static void main(String[] args) {
        for (String arg : args) {
            System.out.println(price(Boolean.parseBoolean(arg)));
        }
    }

    static int price(boolean discount) {
        if (discount) {
            return 80;
        }
        return 100;
    }
}

final class Unused {
    static int value() {
        return 42;
    }
}
