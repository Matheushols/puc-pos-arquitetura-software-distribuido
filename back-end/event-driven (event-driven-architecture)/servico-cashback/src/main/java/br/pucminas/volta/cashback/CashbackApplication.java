package br.pucminas.volta.cashback;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Cashback: calculates each purchase's cashback and moves it through its states as facts arrive. */
@SpringBootApplication
public class CashbackApplication {

    public static void main(String[] args) {
        SpringApplication.run(CashbackApplication.class, args);
    }
}
