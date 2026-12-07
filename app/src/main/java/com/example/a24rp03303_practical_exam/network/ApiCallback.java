package com.example.a24rp03303_practical_exam.network;

public interface ApiCallback<T> {
    void onSuccess(T result, String message);
    void onError(String errorMessage, boolean isConnectionError);
}
