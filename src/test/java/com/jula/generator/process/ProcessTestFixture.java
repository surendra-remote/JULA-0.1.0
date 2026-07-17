package com.jula.generator.process;

public class ProcessTestFixture {
	
	private ProcessTestFixture() {
    }

    public static void main(String[] args) throws InterruptedException {
        String mode = args.length == 0 ? "print" : args[0];
        switch (mode) {
            case "print" -> System.out.print("hello");
            case "sleep" -> Thread.sleep(2_000L);
            default -> throw new IllegalArgumentException("Unsupported mode: " + mode);
        }
    }

}
