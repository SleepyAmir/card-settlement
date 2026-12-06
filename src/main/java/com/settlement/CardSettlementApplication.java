package com.settlement;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Card settlement CLI. There is no web server: the only entry point is
 * {@code feed.json outdir}.
 */
@SpringBootApplication
public class CardSettlementApplication {

    public static void main(String[] args) {
        try {
            SpringApplication.run(CardSettlementApplication.class, args);
        } catch (Exception exception) {
            Throwable cause = rootCause(exception);
            String message = cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage();
            System.err.println("card-settlement failed: " + message);
            System.exit(1);
        }
    }

    private static Throwable rootCause(Throwable throwable) {
        Throwable current = throwable;
        while (current.getCause() != null && current.getCause() != current) {
            current = current.getCause();
        }
        return current;
    }
}
