package daunleak.base.script;

import javax.tools.*;
import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.lang.reflect.Method;
import java.net.URI;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class JavaScriptCompiler {
    private Object compiledInstance = null;
    private Method onTickMethod = null;
    private String sourceCode = "";

    public void compile(String code) throws Exception {
        this.sourceCode = code;
        this.compiledInstance = null;
        this.onTickMethod = null;

        if (code == null || code.trim().isEmpty()) {
            throw new Exception("Код Java пуст");
        }

        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        if (compiler != null) {
            try {
                String fullClassCode = wrapInClassIfNeeded(code);
                String className = "UserScript_" + System.currentTimeMillis();
                fullClassCode = fullClassCode.replace("UserScript", className);

                JavaFileObject file = new JavaStringObject(className, fullClassCode);
                DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();

                MemoryFileManager fileManager = new MemoryFileManager(compiler.getStandardFileManager(diagnostics, null, null));
                JavaCompiler.CompilationTask task = compiler.getTask(null, fileManager, diagnostics, null, null, Collections.singletonList(file));

                if (task.call()) {
                    ClassLoader cl = fileManager.getClassLoader(null);
                    Class<?> clazz = cl.loadClass(className);
                    compiledInstance = clazz.getDeclaredConstructor().newInstance();
                    try {
                        onTickMethod = clazz.getMethod("onTick", ScriptContext.class);
                    } catch (NoSuchMethodException ignored) {
                    }
                    return;
                }
            } catch (Exception ignored) {
            }
        }
    }

    public void executeTick(ScriptContext ctx) throws Exception {
        if (compiledInstance != null && onTickMethod != null) {
            onTickMethod.invoke(compiledInstance, ctx);
            return;
        }

        if (sourceCode == null || sourceCode.trim().isEmpty()) return;

        Map<String, Object> vars = new HashMap<>();
        vars.put("time", System.currentTimeMillis() * 0.003);

        String[] lines = sourceCode.split("\n");
        executeBlock(ctx, lines, 0, lines.length, vars);
    }

    private int executeBlock(ScriptContext ctx, String[] lines, int start, int end, Map<String, Object> vars) throws Exception {
        int i = start;
        while (i < end) {
            String line = lines[i].trim();
            i++;

            if (line.isEmpty() || line.startsWith("//") || line.startsWith("/*") || line.startsWith("*")) continue;

            if (line.startsWith("for ") || line.startsWith("for(")) {
                int loopEnd = findMatchingBraceIndex(lines, i - 1);
                parseAndRunForLoop(ctx, line, lines, i, loopEnd, vars);
                i = loopEnd + 1;
                continue;
            }

            if (line.startsWith("if ") || line.startsWith("if(")) {
                int ifEnd = findMatchingBraceIndex(lines, i - 1);
                String cond = line.substring(line.indexOf("(") + 1, line.lastIndexOf(")")).trim();

                if (evalCondition(ctx, cond, vars)) {
                    executeBlock(ctx, lines, i, ifEnd, vars);
                }
                i = ifEnd + 1;
                continue;
            }

            if (line.contains("ctx.")) {
                executeCtxCall(ctx, line, vars);
                continue;
            }

            if (line.contains("=") && !line.contains("==") && !line.contains("<=") && !line.contains(">=")) {
                executeAssignment(line, vars);
            }
        }
        return i;
    }

    private int findMatchingBraceIndex(String[] lines, int start) {
        int depth = 0;
        for (int i = start; i < lines.length; i++) {
            String l = lines[i].trim();
            for (char c : l.toCharArray()) {
                if (c == '{') depth++;
                if (c == '}') {
                    depth--;
                    if (depth == 0) return i;
                }
            }
        }
        return lines.length - 1;
    }

    private void parseAndRunForLoop(ScriptContext ctx, String header, String[] lines, int bodyStart, int bodyEnd, Map<String, Object> vars) {
        try {
            int p1 = header.indexOf("(");
            int p2 = header.lastIndexOf(")");
            if (p1 == -1 || p2 == -1) return;
            String inner = header.substring(p1 + 1, p2).trim();
            String[] parts = inner.split(";");

            if (parts.length >= 3) {

                executeAssignment(parts[0].trim(), vars);
                String varName = parts[0].split("=")[0].replace("double", "").replace("float", "").replace("int", "").trim();

                String cond = parts[1].trim();

                String stepStr = parts[2].trim();
                double step = 1.0;
                if (stepStr.contains("+=")) {
                    step = evalExpr(stepStr.split("\\+=")[1], vars);
                } else if (stepStr.contains("-=")) {
                    step = -evalExpr(stepStr.split("-=")[1], vars);
                } else if (stepStr.contains("++")) {
                    step = 1.0;
                } else if (stepStr.contains("--")) {
                    step = -1.0;
                }

                int count = 0;
                while (evalCondition(ctx, cond, vars) && count++ < 1000) {
                    executeBlock(ctx, lines, bodyStart, bodyEnd, vars);
                    double currentVal = (Double) vars.getOrDefault(varName, 0.0);
                    vars.put(varName, currentVal + step);
                }
            }
        } catch (Exception ignored) {
        }
    }

    private boolean evalCondition(ScriptContext ctx, String cond, Map<String, Object> vars) {
        if (cond.contains("ctx.isIngame")) return true;
        if (cond.contains("ctx.isLeftClicking")) return ctx != null && ctx.isLeftClicking();
        if (cond.contains("ctx.isRightClicking")) return ctx != null && ctx.isRightClicking();

        if (cond.contains("<=")) {
            String[] parts = cond.split("<=");
            return evalExpr(parts[0], vars) <= evalExpr(parts[1], vars);
        }
        if (cond.contains(">=")) {
            String[] parts = cond.split(">=");
            return evalExpr(parts[0], vars) >= evalExpr(parts[1], vars);
        }
        if (cond.contains("<")) {
            String[] parts = cond.split("<");
            return evalExpr(parts[0], vars) < evalExpr(parts[1], vars);
        }
        if (cond.contains(">")) {
            String[] parts = cond.split(">");
            return evalExpr(parts[0], vars) > evalExpr(parts[1], vars);
        }
        return true;
    }

    private void executeAssignment(String line, Map<String, Object> vars) {
        String clean = line.replace("double", "").replace("float", "").replace("int", "").replace(";", "").trim();
        String[] parts = clean.split("=", 2);
        if (parts.length == 2) {
            String varName = parts[0].trim();
            String valStr = parts[1].trim();
            if (valStr.startsWith("\"") || valStr.startsWith("'")) {
                vars.put(varName, cleanString(valStr));
            } else {
                vars.put(varName, evalExpr(valStr, vars));
            }
        }
    }

    private void executeCtxCall(ScriptContext ctx, String line, Map<String, Object> vars) throws Exception {
        int idx = line.indexOf("ctx.");
        if (idx == -1) return;
        String call = line.substring(idx + 4).trim();
        if (call.endsWith(";")) call = call.substring(0, call.length() - 1).trim();

        int p1 = call.indexOf("(");
        int p2 = call.lastIndexOf(")");
        if (p1 == -1 || p2 == -1) return;

        String method = call.substring(0, p1).trim();
        String argsStr = call.substring(p1 + 1, p2).trim();
        String[] args = argsStr.isEmpty() ? new String[0] : argsStr.split(",");
        for (int i = 0; i < args.length; i++) args[i] = args[i].trim();

        switch (method) {
            case "spawnParticle":
                if (args.length >= 4) {
                    ctx.spawnParticle(cleanString(args[0]), evalExpr(args[1], vars), evalExpr(args[2], vars), evalExpr(args[3], vars));
                }
                break;
            case "spawnEntityNear":
            case "spawnEntity":
                if (args.length >= 4) {
                    ctx.spawnEntityNear(cleanString(args[0]), evalExpr(args[1], vars), evalExpr(args[2], vars), evalExpr(args[3], vars));
                } else if (args.length >= 1) {
                    ctx.spawnEntityNear(cleanString(args[0]), 2.0, 0.0, 0.0);
                }
                break;
            case "drawGlow":
                if (args.length >= 8) {
                    ctx.drawGlow(evalExpr(args[0], vars), evalExpr(args[1], vars), evalExpr(args[2], vars),
                            evalExpr(args[3], vars), (int) evalExpr(args[4], vars), (int) evalExpr(args[5], vars),
                            (int) evalExpr(args[6], vars), (int) evalExpr(args[7], vars));
                } else if (args.length >= 4) {
                    ctx.drawGlow(evalExpr(args[0], vars), evalExpr(args[1], vars), evalExpr(args[2], vars),
                            evalExpr(args[3], vars), 255, 220, 100, 240);
                }
                break;
            case "drawTexture":
                if (args.length >= 9) {
                    ctx.drawTexture(cleanString(args[0]), evalExpr(args[1], vars), evalExpr(args[2], vars), evalExpr(args[3], vars),
                            evalExpr(args[4], vars), (int) evalExpr(args[5], vars), (int) evalExpr(args[6], vars),
                            (int) evalExpr(args[7], vars), (int) evalExpr(args[8], vars));
                }
                break;
            case "drawSolidLine":
                if (args.length >= 10) {
                    ctx.drawSolidLine(evalExpr(args[0], vars), evalExpr(args[1], vars), evalExpr(args[2], vars),
                            evalExpr(args[3], vars), evalExpr(args[4], vars), evalExpr(args[5], vars),
                            (int) evalExpr(args[6], vars), (int) evalExpr(args[7], vars), (int) evalExpr(args[8], vars), (int) evalExpr(args[9], vars));
                }
                break;
            case "drawBall":
                if (args.length >= 8) {
                    ctx.drawBall(evalExpr(args[0], vars), evalExpr(args[1], vars), evalExpr(args[2], vars),
                            evalExpr(args[3], vars), (int) evalExpr(args[4], vars), (int) evalExpr(args[5], vars),
                            (int) evalExpr(args[6], vars), (int) evalExpr(args[7], vars));
                }
                break;
            case "drawHat":
                if (args.length >= 6) {
                    ctx.drawHat(evalExpr(args[0], vars), evalExpr(args[1], vars), (int) evalExpr(args[2], vars),
                            (int) evalExpr(args[3], vars), (int) evalExpr(args[4], vars), (int) evalExpr(args[5], vars));
                }
                break;
            case "drawHatGradient":
                if (args.length >= 3) {
                    ctx.drawHatGradient(evalExpr(args[0], vars), evalExpr(args[1], vars), evalExpr(args[2], vars));
                } else {
                    ctx.drawHatGradient(0.65, 0.35, 1.0);
                }
                break;
            case "giveCustomSword":
                if (args.length >= 2) {
                    ctx.giveCustomSword(cleanString(args[0]), evalExpr(args[1], vars));
                } else {
                    ctx.giveGodSword();
                }
                break;
            case "giveItem":
                if (args.length >= 3) {
                    ctx.giveItem(cleanString(args[0]), cleanString(args[1]), (int) evalExpr(args[2], vars));
                }
                break;
            case "tell":
                if (args.length >= 1) ctx.tell(cleanString(args[0]));
                break;
            case "chat":
                if (args.length >= 1) ctx.chat(cleanString(args[0]));
                break;
            case "printPlayerRadar":
                ctx.printPlayerRadar();
                break;
            case "printCoordinates":
                ctx.printCoordinates();
                break;
            case "healPlayer":
                ctx.healPlayer();
                break;
            case "feedPlayer":
                ctx.feedPlayer();
                break;
            default:
                break;
        }
    }

    private double evalExpr(String expr, Map<String, Object> vars) {
        return evalExpr(null, expr, vars);
    }

    private double evalExpr(ScriptContext ctx, String expr, Map<String, Object> vars) {
        expr = expr.trim();
        if (expr.isEmpty()) return 0.0;

        if (ctx != null) {
            expr = expr.replaceAll("ctx:getTntCount\\(\\)|ctx\\.getTntCount\\(\\)", String.valueOf(ctx.getTntCount()));
            expr = expr.replaceAll("ctx:getLookX\\(\\)|ctx\\.getLookX\\(\\)", String.valueOf(ctx.getLookX()));
            expr = expr.replaceAll("ctx:getLookY\\(\\)|ctx\\.getLookY\\(\\)", String.valueOf(ctx.getLookY()));
            expr = expr.replaceAll("ctx:getLookZ\\(\\)|ctx\\.getLookZ\\(\\)", String.valueOf(ctx.getLookZ()));
            expr = expr.replaceAll("ctx:getPlayerX\\(\\)|ctx\\.getPlayerX\\(\\)", String.valueOf(ctx.getPlayerX()));
            expr = expr.replaceAll("ctx:getPlayerY\\(\\)|ctx\\.getPlayerY\\(\\)", String.valueOf(ctx.getPlayerY()));
            expr = expr.replaceAll("ctx:getPlayerZ\\(\\)|ctx\\.getPlayerZ\\(\\)", String.valueOf(ctx.getPlayerZ()));

            Pattern tntPattern = Pattern.compile("(ctx|ctx:)\\.(getTntRelX|getTntRelY|getTntRelZ|getTntFuse|getTntRelX|getTntRelY|getTntRelZ)\\(([^()]+)\\)");
            Matcher tntM = tntPattern.matcher(expr);
            StringBuffer sbTnt = new StringBuffer();
            while (tntM.find()) {
                String method = tntM.group(2);
                int idx = (int) evalExpr(ctx, tntM.group(3), vars);
                double val = 0;
                if ("getTntRelX".equals(method)) val = ctx.getTntRelX(idx);
                else if ("getTntRelY".equals(method)) val = ctx.getTntRelY(idx);
                else if ("getTntRelZ".equals(method)) val = ctx.getTntRelZ(idx);
                else if ("getTntFuse".equals(method)) val = ctx.getTntFuse(idx);
                tntM.appendReplacement(sbTnt, String.valueOf(val));
            }
            tntM.appendTail(sbTnt);
            expr = sbTnt.toString();
        }

        expr = expr.replaceAll("Math\\.random\\(\\)|math\\.random\\(\\)", String.valueOf(java.util.concurrent.ThreadLocalRandom.current().nextDouble()));

        Pattern maxPattern = Pattern.compile("(Math\\.max|math\\.max|Math\\.min|math\\.min)\\(([^()]+),([^()]+)\\)");
        Matcher maxM = maxPattern.matcher(expr);
        StringBuffer sbMax = new StringBuffer();
        while (maxM.find()) {
            String func = maxM.group(1);
            double v1 = evalExpr(ctx, maxM.group(2), vars);
            double v2 = evalExpr(ctx, maxM.group(3), vars);
            double res = func.toLowerCase().contains("max") ? Math.max(v1, v2) : Math.min(v1, v2);
            maxM.appendReplacement(sbMax, String.valueOf(res));
        }
        maxM.appendTail(sbMax);
        expr = sbMax.toString();

        expr = expr.replaceAll("Math\\.sin|math\\.sin", "SIN");
        expr = expr.replaceAll("Math\\.cos|math\\.cos", "COS");
        expr = expr.replaceAll("Math\\.toRadians|math\\.rad", "RAD");
        expr = expr.replaceAll("System\\.currentTimeMillis\\(\\)", String.valueOf(System.currentTimeMillis()));

        while (expr.contains("SIN(") || expr.contains("COS(") || expr.contains("RAD(")) {
            expr = evalMathFuncs(expr, vars);
        }

        for (Map.Entry<String, Object> entry : vars.entrySet()) {
            if (entry.getValue() instanceof Number) {
                expr = expr.replaceAll("\\b" + Pattern.quote(entry.getKey()) + "\\b", String.valueOf(entry.getValue()));
            }
        }

        return parseSimpleArithmetic(expr);
    }

    private String evalMathFuncs(String expr, Map<String, Object> vars) {
        Pattern pattern = Pattern.compile("(SIN|COS|RAD)\\(([^()]+)\\)");
        Matcher m = pattern.matcher(expr);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            String func = m.group(1);
            double val = evalExpr(m.group(2), vars);
            double res = 0.0;
            if ("SIN".equals(func)) res = Math.sin(val);
            else if ("COS".equals(func)) res = Math.cos(val);
            else if ("RAD".equals(func)) res = Math.toRadians(val);
            m.appendReplacement(sb, String.valueOf(res));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    private double parseSimpleArithmetic(String expr) {
        try {
            expr = expr.replace(" ", "");
            String[] addParts = expr.split("\\+");
            if (addParts.length > 1) {
                double sum = 0;
                for (String p : addParts) sum += parseSimpleArithmetic(p);
                return sum;
            }

            String[] subParts = expr.split("-");
            if (subParts.length > 1 && !expr.startsWith("-")) {
                double res = parseSimpleArithmetic(subParts[0]);
                for (int i = 1; i < subParts.length; i++) res -= parseSimpleArithmetic(subParts[i]);
                return res;
            }

            String[] modParts = expr.split("%");
            if (modParts.length > 1) {
                double res = parseSimpleArithmetic(modParts[0]);
                for (int i = 1; i < modParts.length; i++) res %= parseSimpleArithmetic(modParts[i]);
                return res;
            }

            String[] divParts = expr.split("/");
            if (divParts.length > 1) {
                double res = parseSimpleArithmetic(divParts[0]);
                for (int i = 1; i < divParts.length; i++) res /= parseSimpleArithmetic(divParts[i]);
                return res;
            }

            String[] multParts = expr.split("\\*");
            if (multParts.length > 1) {
                double prod = 1;
                for (String p : multParts) prod *= parseSimpleArithmetic(p);
                return prod;
            }

            return Double.parseDouble(expr);
        } catch (Exception e) {
            return 0.0;
        }
    }

    private String cleanString(String s) {
        s = s.trim();
        if ((s.startsWith("\"") && s.endsWith("\"")) || (s.startsWith("'") && s.endsWith("'"))) {
            return s.substring(1, s.length() - 1);
        }
        return s;
    }

    private String wrapInClassIfNeeded(String code) {
        if (code.contains("class ")) return code;
        return "package daunleak.base.script;\n" +
                "public class UserScript {\n" +
                "    public void onTick(ScriptContext ctx) {\n" +
                code + "\n" +
                "    }\n" +
                "}\n";
    }

    static class JavaStringObject extends SimpleJavaFileObject {
        private final String code;
        JavaStringObject(String name, String code) {
            super(URI.create("string:///" + name.replace('.', '/') + Kind.SOURCE.extension), Kind.SOURCE);
            this.code = code;
        }
        @Override public CharSequence getCharContent(boolean ignoreEncodingErrors) { return code; }
    }

    static class MemoryFileManager extends ForwardingJavaFileManager<StandardJavaFileManager> {
        private final Map<String, ByteArrayOutputStream> classBytes = new HashMap<>();
        MemoryFileManager(StandardJavaFileManager fileManager) { super(fileManager); }
        @Override
        public JavaFileObject getJavaFileForOutput(Location location, String className, JavaFileObject.Kind kind, FileObject sibling) {
            return new SimpleJavaFileObject(URI.create("string:///" + className.replace('.', '/') + kind.extension), kind) {
                @Override
                public OutputStream openOutputStream() {
                    ByteArrayOutputStream baos = new ByteArrayOutputStream();
                    classBytes.put(className, baos);
                    return baos;
                }
            };
        }
        @Override
        public ClassLoader getClassLoader(Location location) {
            return new ClassLoader(super.getClassLoader(location)) {
                @Override
                protected Class<?> findClass(String name) throws ClassNotFoundException {
                    ByteArrayOutputStream baos = classBytes.get(name);
                    if (baos == null) return super.findClass(name);
                    byte[] bytes = baos.toByteArray();
                    return defineClass(name, bytes, 0, bytes.length);
                }
            };
        }
    }
}
