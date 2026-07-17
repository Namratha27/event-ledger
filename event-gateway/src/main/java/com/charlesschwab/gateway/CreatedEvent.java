package com.charlesschwab.gateway;

public class CreatedEvent {
    private final EventResponse event;
    private final boolean duplicate;

    public CreatedEvent(EventResponse event, boolean duplicate) {
        this.event = event;
        this.duplicate = duplicate;
    }

    public EventResponse getEvent() { return event; }
    public boolean isDuplicate() { return duplicate; }
}
