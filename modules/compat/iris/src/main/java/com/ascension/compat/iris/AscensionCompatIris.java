package com.ascension.compat.iris;

import com.ascension.compat.iris.internal.IrisCompatConfig;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;

/**
 * Entry point for {@code ascension-compat-iris}: Tier 2 in ADR-0003, client only, and like the Distant Horizons jar it bridges
 * nothing of ours. It makes a third-party mod do the same work less often (ADR-0046).
 */
@Mod(value = AscensionCompatIris.MOD_ID, dist = Dist.CLIENT)
public final class AscensionCompatIris {

    public static final String MOD_ID = "ascension_compat_iris";

    public AscensionCompatIris(ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, IrisCompatConfig.SPEC);
    }
}
