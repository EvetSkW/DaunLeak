package daunleak.base.script;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class LuaInterpreter {
    private String code = "";

    public void compile(String source) throws Exception {
        this.code = source;
        if (source == null || source.trim().isEmpty()) {
            throw new Exception("Скрипт пуст");
        }
    }

    public void executeTick(ScriptContext ctx) throws Exception {
        if (code == null || code.trim().isEmpty()) return;

        Map<String, Object> vars = new HashMap<>();
        vars.put("time", System.currentTimeMillis() * 0.003);

        String[] lines = code.split("\n");
        executeBlock(ctx, lines, 0, lines.length, vars);
    }

    private int executeBlock(ScriptContext ctx, String[] lines, int start, int end, Map<String, Object> vars) throws Exception {
        int i = start;
        while (i < end) {
            String line = lines[i].trim();
            i++;

            if (line.isEmpty() || line.startsWith("--") || line.startsWith("//")) continue;

            if (line.startsWith("function ") || line.equals("end")) continue;

            if (line.startsWith("while ")) {
                int loopEnd = findEndIndex(lines, i - 1);
                String condition = line.substring(6, line.indexOf("do")).trim();

                int safety = 0;
                while (evalCondition(ctx, condition, vars) && safety++ < 1000) {
                    executeBlock(ctx, lines, i, loopEnd, vars);
                }
                i = loopEnd + 1;
                continue;
            }

            if (line.startsWith("for ")) {
                int loopEnd = findEndIndex(lines, i - 1);
                parseAndRunForLoop(ctx, line, lines, i, loopEnd, vars);
                i = loopEnd + 1;
                continue;
            }

            if (line.startsWith("if ")) {
                int ifEnd = findEndIndex(lines, i - 1);
                String cond = line.substring(3);
                if (cond.contains("then")) cond = cond.substring(0, cond.indexOf("then"));
                cond = cond.trim();

                if (evalCondition(ctx, cond, vars)) {
                    executeBlock(ctx, lines, i, ifEnd, vars);
                }
                i = ifEnd + 1;
                continue;
            }

            if (line.contains("ctx:") || line.contains("ctx.")) {
                executeCtxCall(ctx, line, vars);
                continue;
            }

            if (line.contains("=") && !line.contains("==") && !line.contains("<=") && !line.contains(">=")) {
                executeAssignment(line, vars);
            }
        }
        return i;
    }

    private int findEndIndex(String[] lines, int start) {
        int depth = 0;
        for (int i = start; i < lines.length; i++) {
            String l = lines[i].trim();
            if (l.startsWith("function ") || l.startsWith("while ") || l.startsWith("for ") || (l.startsWith("if ") && l.endsWith("then"))) {
                depth++;
            }
            if (l.equals("end") || l.startsWith("end ")) {
                depth--;
                if (depth == 0) return i;
            }
        }
        return lines.length - 1;
    }

    private void parseAndRunForLoop(ScriptContext ctx, String forHeader, String[] lines, int bodyStart, int bodyEnd, Map<String, Object> vars) throws Exception {

        try {
            String header = forHeader.substring(4, forHeader.indexOf("do")).trim();
            String[] parts = header.split("=", 2);
            String varName = parts[0].trim().replace("local", "").trim();
            String[] range = parts[1].split(",");

            double start = evalExpr(range[0].trim(), vars);
            double limit = evalExpr(range[1].trim(), vars);
            double step = range.length >= 3 ? evalExpr(range[2].trim(), vars) : 1.0;

            int count = 0;
            for (double val = start; (step > 0 ? val <= limit + 1e-6 : val >= limit - 1e-6) && count < 1000; val += step) {
                vars.put(varName, val);
                executeBlock(ctx, lines, bodyStart, bodyEnd, vars);
                count++;
            }
        } catch (Exception ignored) {
        }
    }

    private boolean evalCondition(ScriptContext ctx, String cond, Map<String, Object> vars) {
        cond = cond.replace("then", "").replace("(", "").replace(")", "").trim();
        if (cond.contains("ctx:isIngame") || cond.contains("ctx.isIngame")) return true;
        if (cond.contains("ctx:isLeftClicking") || cond.contains("ctx.isLeftClicking")) return ctx != null && ctx.isLeftClicking();
        if (cond.contains("ctx:isRightClicking") || cond.contains("ctx.isRightClicking")) return ctx != null && ctx.isRightClicking();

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
        if (cond.contains("==")) {
            String[] parts = cond.split("==");
            return Math.abs(evalExpr(parts[0], vars) - evalExpr(parts[1], vars)) < 1e-5;
        }
        return true;
    }

    private void executeAssignment(String line, Map<String, Object> vars) {
        String clean = line.startsWith("local ") ? line.substring(6).trim() : line.trim();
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
        int idx = line.indexOf("ctx");
        if (idx == -1) return;
        String call = line.substring(idx + 4).trim();
        if (call.endsWith(";")) call = call.substring(0, call.length() - 1).trim();

        int parenOpen = call.indexOf("(");
        int parenClose = call.lastIndexOf(")");

        if (parenOpen == -1 || parenClose == -1 || parenClose < parenOpen) return;

        String methodName = call.substring(0, parenOpen).trim();
        String argsStr = call.substring(parenOpen + 1, parenClose).trim();
        String[] rawArgs = argsStr.isEmpty() ? new String[0] : argsStr.split(",");

        for (int i = 0; i < rawArgs.length; i++) {
            rawArgs[i] = rawArgs[i].trim();
        }

        switch (methodName) {
            case "spawnParticle":
                if (rawArgs.length >= 4) {
                    String name = cleanString(rawArgs[0]);
                    double x = evalExpr(rawArgs[1], vars);
                    double y = evalExpr(rawArgs[2], vars);
                    double z = evalExpr(rawArgs[3], vars);
                    ctx.spawnParticle(name, x, y, z);
                }
                break;
            case "spawnEntityNear":
            case "spawnEntity":
                if (rawArgs.length >= 4) {
                    ctx.spawnEntityNear(cleanString(rawArgs[0]), evalExpr(rawArgs[1], vars), evalExpr(rawArgs[2], vars), evalExpr(rawArgs[3], vars));
                } else if (rawArgs.length >= 1) {
                    ctx.spawnEntityNear(cleanString(rawArgs[0]), 2.0, 0.0, 0.0);
                }
                break;
            case "drawGlow":
                if (rawArgs.length >= 8) {
                    ctx.drawGlow(evalExpr(rawArgs[0], vars), evalExpr(rawArgs[1], vars), evalExpr(rawArgs[2], vars),
                            evalExpr(rawArgs[3], vars), (int) evalExpr(rawArgs[4], vars), (int) evalExpr(rawArgs[5], vars),
                            (int) evalExpr(rawArgs[6], vars), (int) evalExpr(rawArgs[7], vars));
                } else if (rawArgs.length >= 4) {
                    ctx.drawGlow(evalExpr(rawArgs[0], vars), evalExpr(rawArgs[1], vars), evalExpr(rawArgs[2], vars),
                            evalExpr(rawArgs[3], vars), 255, 220, 100, 240);
                }
                break;
            case "drawTexture":
                if (rawArgs.length >= 9) {
                    ctx.drawTexture(cleanString(rawArgs[0]), evalExpr(rawArgs[1], vars), evalExpr(rawArgs[2], vars), evalExpr(rawArgs[3], vars),
                            evalExpr(rawArgs[4], vars), (int) evalExpr(rawArgs[5], vars), (int) evalExpr(rawArgs[6], vars),
                            (int) evalExpr(rawArgs[7], vars), (int) evalExpr(rawArgs[8], vars));
                }
                break;
            case "drawSolidLine":
                if (rawArgs.length >= 10) {
                    ctx.drawSolidLine(evalExpr(rawArgs[0], vars), evalExpr(rawArgs[1], vars), evalExpr(rawArgs[2], vars),
                            evalExpr(rawArgs[3], vars), evalExpr(rawArgs[4], vars), evalExpr(rawArgs[5], vars),
                            (int) evalExpr(rawArgs[6], vars), (int) evalExpr(rawArgs[7], vars), (int) evalExpr(rawArgs[8], vars), (int) evalExpr(rawArgs[9], vars));
                }
                break;
            case "drawBall":
                if (rawArgs.length >= 8) {
                    ctx.drawBall(evalExpr(rawArgs[0], vars), evalExpr(rawArgs[1], vars), evalExpr(rawArgs[2], vars),
                            evalExpr(rawArgs[3], vars), (int) evalExpr(rawArgs[4], vars), (int) evalExpr(rawArgs[5], vars),
                            (int) evalExpr(rawArgs[6], vars), (int) evalExpr(rawArgs[7], vars));
                }
                break;
            case "drawHat":
                if (rawArgs.length >= 6) {
                    ctx.drawHat(evalExpr(rawArgs[0], vars), evalExpr(rawArgs[1], vars), (int) evalExpr(rawArgs[2], vars),
                            (int) evalExpr(rawArgs[3], vars), (int) evalExpr(rawArgs[4], vars), (int) evalExpr(rawArgs[5], vars));
                }
                break;
            case "drawHatGradient":
                if (rawArgs.length >= 3) {
                    ctx.drawHatGradient(evalExpr(rawArgs[0], vars), evalExpr(rawArgs[1], vars), evalExpr(rawArgs[2], vars));
                } else {
                    ctx.drawHatGradient(0.65, 0.35, 1.0);
                }
                break;
            case "giveCustomSword":
                if (rawArgs.length >= 2) {
                    ctx.giveCustomSword(cleanString(rawArgs[0]), evalExpr(rawArgs[1], vars));
                } else {
                    ctx.giveGodSword();
                }
                break;
            case "giveItem":
                if (rawArgs.length >= 3) {
                    ctx.giveItem(cleanString(rawArgs[0]), cleanString(rawArgs[1]), (int) evalExpr(rawArgs[2], vars));
                }
                break;
            case "tell":
                if (rawArgs.length >= 1) ctx.tell(cleanString(rawArgs[0]));
                break;
            case "chat":
                if (rawArgs.length >= 1) ctx.chat(cleanString(rawArgs[0]));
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
            expr = expr.replaceAll("ctx:getLookX\\(\\)|ctx\\.getLookX\\(\\)", String.valueOf(ctx.getLookX()));
            expr = expr.replaceAll("ctx:getLookY\\(\\)|ctx\\.getLookY\\(\\)", String.valueOf(ctx.getLookY()));
            expr = expr.replaceAll("ctx:getLookZ\\(\\)|ctx\\.getLookZ\\(\\)", String.valueOf(ctx.getLookZ()));
            expr = expr.replaceAll("ctx:getPlayerX\\(\\)|ctx\\.getPlayerX\\(\\)", String.valueOf(ctx.getPlayerX()));
            expr = expr.replaceAll("ctx:getPlayerY\\(\\)|ctx\\.getPlayerY\\(\\)", String.valueOf(ctx.getPlayerY()));
            expr = expr.replaceAll("ctx:getPlayerZ\\(\\)|ctx\\.getPlayerZ\\(\\)", String.valueOf(ctx.getPlayerZ()));
        }

        expr = expr.replaceAll("Math\\.sin|math\\.sin", "SIN");
        expr = expr.replaceAll("Math\\.cos|math\\.cos", "COS");
        expr = expr.replaceAll("Math\\.toRadians|math\\.rad", "RAD");
        expr = expr.replaceAll("System\\.currentTimeMillis\\(\\)", String.valueOf(System.currentTimeMillis()));
        expr = expr.replaceAll("os\\.clock\\(\\)", String.valueOf(System.currentTimeMillis() * 0.001));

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
}
