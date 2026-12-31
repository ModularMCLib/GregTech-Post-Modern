package com.modularmc.gtpm.integration.iris;

import com.modularmc.gtpm.config.IrisBloomPolicy;

import net.irisshaders.iris.shaderpack.ShaderPack;
import net.irisshaders.iris.shaderpack.loading.ProgramArrayId;
import net.irisshaders.iris.shaderpack.loading.ProgramId;
import net.irisshaders.iris.shaderpack.option.values.OptionValues;
import net.irisshaders.iris.shaderpack.programs.ProgramFallbackResolver;
import net.irisshaders.iris.shaderpack.programs.ProgramSet;
import net.irisshaders.iris.shaderpack.programs.ProgramSource;

import org.jspecify.annotations.NullMarked;

import java.util.regex.Pattern;

/** 只分析 Iris 按当前选项预处理后的有效程序。采样和后处理均为启发式判断，不能保证光影的实际视觉效果。 */
@NullMarked
public record IrisCapabilities(boolean specular, boolean bloom, String evidence) {

    private static final Pattern COMMENTS = Pattern.compile("(?s)/\\*.*?\\*/|//[^\\n]*");
    private static final Pattern SPECULAR = Pattern.compile(
            "\\b(?:texture(?:2D|Grad|Lod|Proj|Offset|Gather|2DLod|2DGradARB)?|texelFetch)\\s*\\(\\s*specular\\s*,");
    private static final Pattern BLOOM = Pattern.compile(
            "(?i)\\b\\w*bloom(?!fog)\\w*\\s*(?:[+*/-]?=|\\()|[+*=]\\s*\\w*bloom(?!fog)\\w*\\b");

    public static IrisCapabilities detect(ShaderPack pack, ProgramSet programs) {
        var options = pack.getShaderPackOptions().getOptionValues();
        var resolver = new ProgramFallbackResolver(programs);
        boolean pbr = samplesSpecular(resolver, ProgramId.TerrainSolid) ||
                samplesSpecular(resolver, ProgramId.TerrainCutout);
        if (!bloomAllowed(options)) return new IrisCapabilities(pbr, false, "bloom option disabled");

        for (var pass : programs.getComposite(ProgramArrayId.Composite)) {
            if (pass != null && hasBloom(pass)) return new IrisCapabilities(pbr, true, pass.getName());
        }
        var last = programs.get(ProgramId.Final).filter(IrisCapabilities::hasBloom);
        return new IrisCapabilities(pbr, last.isPresent(), last.map(ProgramSource::getName).orElse("no bloom pass"));
    }

    private static boolean samplesSpecular(ProgramFallbackResolver resolver, ProgramId program) {
        return resolver.resolve(program).filter(ProgramSource::isValid)
                .flatMap(ProgramSource::getFragmentSource)
                .map(source -> SPECULAR.matcher(COMMENTS.matcher(source).replaceAll(" ")).find()).orElse(false);
    }

    private static boolean hasBloom(ProgramSource pass) {
        return pass.isValid() && pass.getFragmentSource()
                .map(source -> BLOOM.matcher(COMMENTS.matcher(source).replaceAll(" ")).find()).orElse(false);
    }

    private static boolean bloomAllowed(OptionValues options) {
        var set = options.getOptionSet();
        for (String key : new String[] { "BLOOM", "ENABLE_BLOOM", "BLOOM_ENABLED", "BLOOM_STRENGTH",
                "BLOOM_INTENSITY" }) {
            if (set.getBooleanOptions().containsKey(key) && !options.getBooleanValueOrDefault(key)) return false;
            if (set.getStringOptions().containsKey(key)) {
                String value = options.getStringValueOrDefault(key);
                if (value.equalsIgnoreCase("off") || value.equalsIgnoreCase("false") ||
                        value.matches("0(?:\\.0*)?[fF]?"))
                    return false;
            }
        }
        return true;
    }

    public IrisBloomPolicy resolve(IrisBloomPolicy policy) {
        if (policy != IrisBloomPolicy.AUTO) return policy;
        return specular && bloom ? IrisBloomPolicy.NATIVE_ONLY : IrisBloomPolicy.OVERLAY;
    }
}
