package core.common;

@FunctionalInterface
public interface ActorProvider {
    Actor current();
}