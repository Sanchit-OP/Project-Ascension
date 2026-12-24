/**
 * What a server's journal is told (ADR-0045): a module says that something worth remembering happened, and does not know
 * whether anybody writes it down. {@code ascension-journal} does, when it is there; without it every call here does nothing.
 *
 * <p>Semver contract, like every {@code api} package (ADR-0003).
 */
@ParametersAreNonnullByDefault
package com.ascension.core.api.journal;

import javax.annotation.ParametersAreNonnullByDefault;
