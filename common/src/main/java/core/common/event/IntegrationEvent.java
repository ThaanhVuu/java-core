package core.common.event;

public interface IntegrationEvent extends DomainEvent{
    String topic();
    String key();
}
