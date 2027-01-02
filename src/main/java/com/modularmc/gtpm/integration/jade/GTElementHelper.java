package com.modularmc.gtpm.integration.jade;

import snownee.jade.api.fluid.JadeFluidObject;
import snownee.jade.api.ui.Element;
import snownee.jade.api.ui.JadeUI;

public class GTElementHelper {

    public static Element smallFluid(JadeFluidObject fluid) {
        return JadeUI.fluid(fluid).size(10, 10).offset(0, -1);
    }
}
