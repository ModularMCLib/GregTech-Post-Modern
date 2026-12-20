package com.modularmc.gtpm.api.capability;

/**
 * Sided access to the connected computation network on the level thread.
 * A port and its cable share the same budget. Requests never walk upstream providers.
 */
public interface IOpticalComputationProvider {

    /** Return up to the requested CWU/t from this tick's surplus. Simulation does not debit the network. */
    long requestCWUt(long cwut, boolean simulate);

    /** Return total online production in CWU/t, including work already assigned this tick. */
    long getMaxCWUt();

    /** Whether this endpoint can supply a network switch. */
    boolean canBridge();
}
