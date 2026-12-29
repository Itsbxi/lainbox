package top.niunaijun.blackreflection.compiler;

import java.io.IOException;
import java.io.Writer;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.Filer;
import javax.annotation.processing.Messager;
import javax.annotation.processing.ProcessingEnvironment;
import javax.annotation.processing.RoundEnvironment;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.PackageElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;
import javax.lang.model.type.MirroredTypeException;
import javax.lang.model.type.TypeMirror;
import javax.tools.Diagnostic;
import javax.tools.JavaFileObject;

import top.niunaijun.blackreflection.annotation.BClass;
import top.niunaijun.blackreflection.annotation.BClassName;
import top.niunaijun.blackreflection.annotation.BConstructor;
import top.niunaijun.blackreflection.annotation.BField;
import top.niunaijun.blackreflection.annotation.BMethod;
import top.niunaijun.blackreflection.annotation.BParamClass;
import top.niunaijun.blackreflection.annotation.BParamClassName;
import top.niunaijun.blackreflection.annotation.BStaticField;
import top.niunaijun.blackreflection.annotation.BStaticMethod;

public class BlackReflectionProcessor extends AbstractProcessor {
    private Filer filer;
    private Messager messager;

    @Override
    public synchronized void init(ProcessingEnvironment processingEnv) {
        super.init(processingEnv);
        this.filer = processingEnv.getFiler();
        this.messager = processingEnv.getMessager();
    }

    @Override
    public Set<String> getSupportedAnnotationTypes() {
        Set<String> types = new LinkedHashSet<>();
        types.add(BClass.class.getCanonicalName());
        types.add(BClassName.class.getCanonicalName());
        return types;
    }

    @Override
    public SourceVersion getSupportedSourceVersion() {
        return SourceVersion.latestSupported();
    }

    @Override
    public boolean process(Set<? extends TypeElement> annotations, RoundEnvironment roundEnv) {
        Set<TypeElement> targets = new LinkedHashSet<>();
        for (Element e : roundEnv.getElementsAnnotatedWith(BClassName.class)) {
            if (e instanceof TypeElement) {
                targets.add((TypeElement) e);
            }
        }
        for (Element e : roundEnv.getElementsAnnotatedWith(BClass.class)) {
            if (e instanceof TypeElement) {
                targets.add((TypeElement) e);
            }
        }

        for (TypeElement type : targets) {
            try {
                generateForType(type);
            } catch (IOException ex) {
                messager.printMessage(Diagnostic.Kind.ERROR,
                        "Failed generating BlackReflection stubs for " + type.getQualifiedName() + ": " + ex.getMessage(),
                        type);
            }
        }
        return true;
    }

    private void generateForType(TypeElement type) throws IOException {
        String pkg = getPackageName(type);
        String baseName = getCombinedName(type);
        String targetClassName = getTargetClassName(type);

        List<ExecutableElement> fields = new ArrayList<>();
        List<ExecutableElement> staticFields = new ArrayList<>();
        List<ExecutableElement> methods = new ArrayList<>();
        List<ExecutableElement> staticMethods = new ArrayList<>();
        List<ExecutableElement> constructors = new ArrayList<>();

        for (Element enclosed : type.getEnclosedElements()) {
            if (enclosed.getKind() != ElementKind.METHOD) {
                continue;
            }
            ExecutableElement m = (ExecutableElement) enclosed;
            if (m.getAnnotation(BField.class) != null) {
                fields.add(m);
            }
            if (m.getAnnotation(BStaticField.class) != null) {
                staticFields.add(m);
            }
            if (m.getAnnotation(BMethod.class) != null) {
                methods.add(m);
            }
            if (m.getAnnotation(BStaticMethod.class) != null) {
                staticMethods.add(m);
            }
            if (m.getAnnotation(BConstructor.class) != null) {
                constructors.add(m);
            }
        }

        String staticName = baseName + "Static";
        String contextName = baseName + "Context";
        String brName = "BR" + baseName;

        writeStaticInterface(pkg, staticName, targetClassName, staticFields, staticMethods, constructors);
        writeContextInterface(pkg, contextName, targetClassName, fields, methods);
        writeBrClass(pkg, brName, staticName, contextName);
    }

    private void writeStaticInterface(
            String pkg,
            String staticName,
            String targetClassName,
            List<ExecutableElement> staticFields,
            List<ExecutableElement> staticMethods,
            List<ExecutableElement> constructors
    ) throws IOException {
        JavaFileObject file = filer.createSourceFile(pkg + "." + staticName);
        try (Writer w = file.openWriter()) {
            w.write("package " + pkg + ";\n\n");
            w.write("import top.niunaijun.blackreflection.annotation.BClassNameNotProcess;\n");
            w.write("import top.niunaijun.blackreflection.annotation.BConstructorNotProcess;\n");
            w.write("import top.niunaijun.blackreflection.annotation.BFieldCheckNotProcess;\n");
            w.write("import top.niunaijun.blackreflection.annotation.BFieldNotProcess;\n");
            w.write("import top.niunaijun.blackreflection.annotation.BFieldSetNotProcess;\n");
            w.write("import top.niunaijun.blackreflection.annotation.BMethodCheckNotProcess;\n");
            w.write("import top.niunaijun.blackreflection.annotation.BParamClass;\n");
            w.write("import top.niunaijun.blackreflection.annotation.BParamClassName;\n\n");
            w.write("@BClassNameNotProcess(\"" + escapeJava(targetClassName) + "\")\n");
            w.write("public interface " + staticName + " {\n");

            for (ExecutableElement f : staticFields) {
                String name = f.getSimpleName().toString();
                String ret = boxType(f.getReturnType().toString());
                w.write("    @BFieldNotProcess\n");
                w.write("    " + ret + " " + name + "();\n");
                w.write("    @BFieldCheckNotProcess\n");
                w.write("    java.lang.reflect.Field _check_" + name + "();\n");
                w.write("    @BFieldSetNotProcess\n");
                w.write("    void _set_" + name + "(Object value);\n\n");
            }

            for (ExecutableElement m : staticMethods) {
                String name = m.getSimpleName().toString();
                String ret = m.getReturnType().toString();
                String params = formatParams(m.getParameters());
                w.write("    " + ret + " " + name + "(" + params + ");\n");
                w.write("    @BMethodCheckNotProcess\n");
                w.write("    java.lang.reflect.Method _check_" + name + "(" + params + ");\n\n");
            }

            for (ExecutableElement c : constructors) {
                String ret = c.getReturnType().toString();
                String params = formatParams(c.getParameters());
                w.write("    @BConstructorNotProcess\n");
                w.write("    " + ret + " _new(" + params + ");\n\n");
            }

            w.write("}\n");
        }
    }

    private void writeContextInterface(
            String pkg,
            String contextName,
            String targetClassName,
            List<ExecutableElement> fields,
            List<ExecutableElement> methods
    ) throws IOException {
        JavaFileObject file = filer.createSourceFile(pkg + "." + contextName);
        try (Writer w = file.openWriter()) {
            w.write("package " + pkg + ";\n\n");
            w.write("import top.niunaijun.blackreflection.annotation.BClassNameNotProcess;\n");
            w.write("import top.niunaijun.blackreflection.annotation.BFieldCheckNotProcess;\n");
            w.write("import top.niunaijun.blackreflection.annotation.BFieldNotProcess;\n");
            w.write("import top.niunaijun.blackreflection.annotation.BFieldSetNotProcess;\n");
            w.write("import top.niunaijun.blackreflection.annotation.BMethodCheckNotProcess;\n");
            w.write("import top.niunaijun.blackreflection.annotation.BParamClass;\n");
            w.write("import top.niunaijun.blackreflection.annotation.BParamClassName;\n\n");
            w.write("@BClassNameNotProcess(\"" + escapeJava(targetClassName) + "\")\n");
            w.write("public interface " + contextName + " {\n");

            for (ExecutableElement f : fields) {
                String name = f.getSimpleName().toString();
                String ret = boxType(f.getReturnType().toString());
                w.write("    @BFieldNotProcess\n");
                w.write("    " + ret + " " + name + "();\n");
                w.write("    @BFieldCheckNotProcess\n");
                w.write("    java.lang.reflect.Field _check_" + name + "();\n");
                w.write("    @BFieldSetNotProcess\n");
                w.write("    void _set_" + name + "(Object value);\n\n");
            }

            for (ExecutableElement m : methods) {
                String name = m.getSimpleName().toString();
                String ret = m.getReturnType().toString();
                String params = formatParams(m.getParameters());
                w.write("    " + ret + " " + name + "(" + params + ");\n");
                w.write("    @BMethodCheckNotProcess\n");
                w.write("    java.lang.reflect.Method _check_" + name + "(" + params + ");\n\n");
            }

            w.write("}\n");
        }
    }

    private void writeBrClass(
            String pkg,
            String brName,
            String staticName,
            String contextName
    ) throws IOException {
        JavaFileObject file = filer.createSourceFile(pkg + "." + brName);
        try (Writer w = file.openWriter()) {
            w.write("package " + pkg + ";\n\n");
            w.write("import top.niunaijun.blackreflection.BlackReflection;\n");
            w.write("import top.niunaijun.blackreflection.utils.ClassUtil;\n\n");
            w.write("public class " + brName + " {\n");
            w.write("    public static " + staticName + " get() {\n");
            w.write("        return BlackReflection.create(" + staticName + ".class, null, false);\n");
            w.write("    }\n\n");
            w.write("    public static " + staticName + " getWithException() {\n");
            w.write("        return BlackReflection.create(" + staticName + ".class, null, true);\n");
            w.write("    }\n\n");
            w.write("    public static " + contextName + " get(Object caller) {\n");
            w.write("        return BlackReflection.create(" + contextName + ".class, caller, false);\n");
            w.write("    }\n\n");
            w.write("    public static " + contextName + " getWithException(Object caller) {\n");
            w.write("        return BlackReflection.create(" + contextName + ".class, caller, true);\n");
            w.write("    }\n\n");
            w.write("    public static Class<?> getRealClass() {\n");
            w.write("        return ClassUtil.classReady(" + contextName + ".class);\n");
            w.write("    }\n");
            w.write("}\n");
        }
    }

    private String formatParams(List<? extends VariableElement> params) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < params.size(); i++) {
            if (i > 0) sb.append(", ");
            VariableElement p = params.get(i);
            BParamClassName paramClassName = p.getAnnotation(BParamClassName.class);
            if (paramClassName != null) {
                sb.append("@BParamClassName(\"").append(escapeJava(paramClassName.value())).append("\") ");
            }
            BParamClass paramClass = p.getAnnotation(BParamClass.class);
            if (paramClass != null) {
                String classType = getBParamClassValue(paramClass);
                sb.append("@BParamClass(").append(classType).append(".class) ");
            }
            sb.append(p.asType().toString()).append(" ").append(p.getSimpleName().toString());
        }
        return sb.toString();
    }

    private String getBParamClassValue(BParamClass annotation) {
        try {
            return annotation.value().getCanonicalName();
        } catch (MirroredTypeException ex) {
            TypeMirror mirror = ex.getTypeMirror();
            return mirror.toString();
        }
    }

    private String getPackageName(TypeElement type) {
        Element cur = type.getEnclosingElement();
        while (cur != null && !(cur instanceof PackageElement)) {
            cur = cur.getEnclosingElement();
        }
        return cur == null ? "" : ((PackageElement) cur).getQualifiedName().toString();
    }

    private String getCombinedName(TypeElement type) {
        StringBuilder sb = new StringBuilder();
        Element cur = type;
        while (cur != null && !(cur instanceof PackageElement)) {
            sb.insert(0, cur.getSimpleName().toString());
            cur = cur.getEnclosingElement();
        }
        return sb.toString();
    }

    private String getTargetClassName(TypeElement type) {
        BClassName bClassName = type.getAnnotation(BClassName.class);
        if (bClassName != null) {
            return bClassName.value();
        }
        BClass bClass = type.getAnnotation(BClass.class);
        if (bClass != null) {
            try {
                return bClass.value().getCanonicalName();
            } catch (MirroredTypeException ex) {
                return ex.getTypeMirror().toString();
            }
        }
        return type.getQualifiedName().toString();
    }

    private String boxType(String type) {
        switch (type) {
            case "int": return "java.lang.Integer";
            case "boolean": return "java.lang.Boolean";
            case "long": return "java.lang.Long";
            case "float": return "java.lang.Float";
            case "double": return "java.lang.Double";
            case "short": return "java.lang.Short";
            case "byte": return "java.lang.Byte";
            case "char": return "java.lang.Character";
            default: return type;
        }
    }

    private String escapeJava(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
