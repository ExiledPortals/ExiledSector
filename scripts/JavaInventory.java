import com.sun.source.tree.AnnotatedTypeTree;
import com.sun.source.tree.ClassTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.MemberSelectTree;
import com.sun.source.tree.MethodTree;
import com.sun.source.tree.Tree;
import com.sun.source.util.JavacTask;
import com.sun.source.util.SourcePositions;
import com.sun.source.util.TreeScanner;
import com.sun.source.util.Trees;

import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.ToolProvider;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.URI;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static java.nio.charset.StandardCharsets.UTF_8;

/** Parse only. Resolving symbols would require game jars and introduce synthetic declarations. */
public final class JavaInventory {
    /**
     * @sps java-inventory.main
     * @what Parse indexed sources with the Java 17 grammar and emit one JSON line per declaration.
     * @params args - unused launcher arguments
     * @pre Each input line contains a decimal index, a tab and Base64-encoded UTF-8 source.
     * @sideEffects Reads stdin and writes stdout. Reports syntax errors on stderr and exits unsuccessfully.
     * @throws IOException - input, compiler file manager or output failure
     * @throws IllegalArgumentException - invalid index or Base64 encoding
     */
    public static void main(String[] args) throws IOException {
        var input = new BufferedReader(new InputStreamReader(System.in, UTF_8));
        var sources = new ArrayList<JavaFileObject>();
        for (String line; (line = input.readLine()) != null; ) {
            int tab = line.indexOf('\t');
            int index = Integer.parseInt(line, 0, tab, 10);
            String text = new String(Base64.getDecoder().decode(line.substring(tab + 1)), UTF_8);
            sources.add(new SimpleJavaFileObject(URI.create("mem:///" + index), JavaFileObject.Kind.SOURCE) {
                /**
                 * @sps java-inventory.source
                 * @what Supply the decoded source directly to javac.
                 * @params ignoreEncodingErrors - unused because the input was already decoded
                 * @returns Source text with any leading BOM replaced by a space to preserve offsets.
                 * @sideEffects none
                 */
                @Override
                public CharSequence getCharContent(boolean ignoreEncodingErrors) {
                    return text.startsWith("\ufeff") ? " " + text.substring(1) : text;
                }
            });
        }

        var compiler = ToolProvider.getSystemJavaCompiler();
        var output = new PrintWriter(System.out, false, UTF_8);
        try (var files = compiler.getStandardFileManager(null, Locale.ROOT, UTF_8)) {
            // Bound the number of syntax trees held at once for full scans.
            for (int from = 0; from < sources.size(); from += 256) {
                var batch = sources.subList(from, Math.min(from + 256, sources.size()));
                var diagnostics = new DiagnosticCollector<JavaFileObject>();
                var task = (JavacTask) compiler.getTask(null, files, diagnostics,
                        List.of("-proc:none", "-source", "17"), null, batch);
                var units = task.parse();
                for (var diagnostic : diagnostics.getDiagnostics()) {
                    if (diagnostic.getKind() == Diagnostic.Kind.ERROR) {
                        System.err.printf("Java input %s, line %d: %s%n", diagnostic.getSource().getName().substring(1),
                                diagnostic.getLineNumber(), diagnostic.getMessage(Locale.ROOT));
                        System.exit(1);
                    }
                }
                var positions = Trees.instance(task).getSourcePositions();
                for (var unit : units) {
                    writeDeclarations(unit, positions, output);
                }
            }
        }
        if (output.checkError()) {
            throw new IOException("Could not write the Java inventory");
        }
    }

    /**
     * @sps java-inventory.declarations
     * @what Traverse explicit methods and constructors, including declarations in local and anonymous classes.
     * @params unit - parsed compilation unit named by input index
     * @params positions - compiler offsets for this unit
     * @params output - JSON lines destination
     * @sideEffects Reads source text from the compilation unit and writes declarations in traversal order.
     * @throws IOException - the compiler cannot supply the source text
     */
    private static void writeDeclarations(CompilationUnitTree unit, SourcePositions positions, PrintWriter output) throws IOException {
        String index = unit.getSourceFile().getName().substring(1);
        CharSequence source = unit.getSourceFile().getCharContent(true);
        new TreeScanner<Void, String>() {
            private int anonymous;

            /**
             * @sps java-inventory.class
             * @what Extend the enclosing type path while visiting a class and its members.
             * @params tree - current class, interface, annotation, enum or record
             * @params owner - enclosing type path, empty at the top level
             * @returns Null after traversing the members.
             * @sideEffects Numbers anonymous classes per input and visits nested declarations.
             */
            @Override
            public Void visitClass(ClassTree tree, String owner) {
                String name = tree.getSimpleName().toString();
                if (name.isEmpty()) {
                    name = "<anonymous" + ++anonymous + ">";
                }
                return super.visitClass(tree, owner.isEmpty() ? name : owner + "." + name);
            }

            /**
             * @sps java-inventory.method
             * @what Emit a UTF-16 declaration span and compact constructor component types, using the parsed type when source offsets are unavailable.
             * @params tree - explicit declaration including modifiers, parameters and throws clause
             * @params owner - declaring type path
             * @returns Null after traversing the declaration.
             * @sideEffects Appends one record and any nested records to the output.
             */
            @Override
            public Void visitMethod(MethodTree tree, String owner) {
                Tree result = tree.getReturnType();
                String name = result == null ? owner.substring(owner.lastIndexOf('.') + 1) : tree.getName().toString();
                long start = positions.getStartPosition(unit, tree);
                var params = tree.getParameters();
                // A compact constructor borrows its parameters from the record header, before its own span.
                String components = "";
                if (result == null && !params.isEmpty() && positions.getStartPosition(unit, params.get(0)) < start) {
                    components = ",\"parameterTypes\":" + names(params.stream().map(p -> {
                        long from = positions.getStartPosition(unit, p);
                        long to = positions.getEndPosition(unit, p.getType());
                        // javac can omit the end position on a borrowed component type.
                        if (from < 0 || to <= from || to > source.length()) return p.getType().toString();
                        return source.subSequence((int) from, (int) to).toString();
                    }));
                }
                output.println("{\"index\":" + index + ",\"name\":" + quote(owner + "." + name)
                        + ",\"start\":" + start
                        + ",\"end\":" + positions.getEndPosition(unit, tree)
                        + ",\"params\":" + names(params.stream().map(p -> p.getName().toString())) + components
                        + ",\"returns\":" + (result != null && !result.toString().equals("void"))
                        + ",\"throws\":" + names(tree.getThrows().stream().map(JavaInventory::exceptionName)) + "}");
                return super.visitMethod(tree, owner);
            }
        }.scan(unit, "");
    }

    /**
     * @sps java-inventory.exception
     * @what Extract the simple name of a declared exception.
     * @params type - throws clause type with possible annotations and qualification
     * @returns Final type identifier.
     * @sideEffects none
     */
    private static String exceptionName(Tree type) {
        while (type instanceof AnnotatedTypeTree annotated) {
            type = annotated.getUnderlyingType();
        }
        return type instanceof MemberSelectTree member ? member.getIdentifier().toString() : type.toString();
    }

    /**
     * @sps java-inventory.names
     * @what Format name lists as JSON arrays.
     * @params identifiers - identifiers or annotated type names
     * @returns Quoted strings in encounter order inside brackets.
     * @sideEffects Consumes the stream.
     */
    private static String names(Stream<String> identifiers) {
        return identifiers.map(JavaInventory::quote).collect(Collectors.joining(",", "[", "]"));
    }

    /**
     * @sps java-inventory.quote
     * @what Escape quotes, backslashes and nonprintable or non-ASCII UTF-16 units for line-delimited JSON.
     * @params value - identifier or source text, possibly containing multiline annotations
     * @returns A quoted JSON string representing the input.
     * @sideEffects none
     */
    private static String quote(String value) {
        var json = new StringBuilder("\"");
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c < ' ' || c > '~') {
                json.append("\\u").append(HexFormat.of().toHexDigits(c));
            } else {
                if (c == '"' || c == '\\') json.append('\\');
                json.append(c);
            }
        }
        return json.append('"').toString();
    }
}
