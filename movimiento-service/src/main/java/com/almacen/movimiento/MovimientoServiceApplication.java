package com.almacen.movimiento;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication
@EnableFeignClients
public class MovimientoServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(MovimientoServiceApplication.class, args);
    }
}
