package dev.skysurveyor;

import java.io.IOException;
import java.io.InputStream;
import java.lang.classfile.ClassFile;
import java.lang.classfile.CodeElement;
import java.lang.classfile.MethodModel;
import java.lang.classfile.instruction.ConstantInstruction;
import java.lang.classfile.instruction.InvokeInstruction;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

class BundledOwoTest {
	private static final String BLUR = "/io/wispforest/owo/ui/renderstate/BlurQuadElementRenderState$Uniforms.class";
	private static final String STORAGE = "net/minecraft/client/renderer/DynamicGpuDataStorageMapped";
	private static final int USAGE_UNIFORM = 128;

	// Vulkan refuses a buffer without a real usage and the game stops at startup, OpenGL lets it pass
	@Test
	void blurBufferIsAUniformBuffer() throws IOException {
		List<Integer> usages = new ArrayList<>();
		try (InputStream in = BundledOwoTest.class.getResourceAsStream(BLUR)) {
			assertNotNull(in);
			for (MethodModel method : ClassFile.of().parse(in.readAllBytes()).methods()) {
				method.code().ifPresent(code -> usages.addAll(usages(code.elementList())));
			}
		}
		assumeFalse(usages.isEmpty(), "26.2 has no usage to pass");
		assertEquals(List.of(USAGE_UNIFORM), usages);
	}

	// the constructor takes (name, size, usage, capacity), so usage is the constant before the last
	private static List<Integer> usages(List<CodeElement> code) {
		List<Integer> usages = new ArrayList<>();
		List<Integer> numbers = new ArrayList<>();
		for (CodeElement element : code) {
			if (element instanceof ConstantInstruction constant && constant.constantValue() instanceof Integer number) {
				numbers.add(number);
			} else if (element instanceof InvokeInstruction call && call.owner().asInternalName().equals(STORAGE)
					&& call.name().equalsString("<init>")) {
				usages.add(numbers.get(numbers.size() - 2));
			}
		}
		return usages;
	}
}
