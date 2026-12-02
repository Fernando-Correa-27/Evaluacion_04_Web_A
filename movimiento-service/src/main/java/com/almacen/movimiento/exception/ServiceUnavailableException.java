package com.almacen.movimiento.exception;

public class ServiceUnavailableException extends RuntimeException {
    public ServiceUnavailableException(String m) {
        super(m);
    }
}
