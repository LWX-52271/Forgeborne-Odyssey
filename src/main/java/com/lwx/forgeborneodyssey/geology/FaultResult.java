package com.lwx.forgeborneodyssey.geology;

record FaultResult(float verticalOffset, RockClass brecciaRock) {
    static final FaultResult NONE = new FaultResult(0, null);

    boolean inDamageZone() {
        return brecciaRock != null;
    }
}