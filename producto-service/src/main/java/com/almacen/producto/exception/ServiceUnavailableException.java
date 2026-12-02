package com.almacen.producto.exception;

public class ServiceUnavailableException extends RuntimeException {
    public ServiceUnavailableException(String m) {
        super(m);
    }
}
