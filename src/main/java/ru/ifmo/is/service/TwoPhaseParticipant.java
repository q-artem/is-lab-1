package ru.ifmo.is.service;

public interface TwoPhaseParticipant {
    String name();

    void prepare();

    void commit();

    void rollback();
}
