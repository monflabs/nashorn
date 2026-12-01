OpenJDK Nashorn Changelog
=========================

Unreleased
----------
`   ` `           ` **Debugger: values under the mouse, watches from the source, and the columns.** While paused, the mouse over a variable of the source shows its value in a tooltip, as in Chrome: the identifier with the member accesses before it (`obj.prop` over `prop` of `obj.prop.leaf`), evaluated in the selected frame, not an optional chain or a computed member; an object is shown in a popup, as a tree that opens like the Scope pane's, and the values appear after half the delay of the other tooltips. The context menu of the source has **Add to Watches**, for the selected text. The panel's columns start at shares of its width: the scripts at 15% (at least 120 pixels), the sidebar at 25% (at least 220), the source the rest; the source had 560 pixels and the sidebar all the rest, which in a wide window was most of it.

`   ` `           ` **Debugger: the Scope and Watch panes keep what is open.** Each refresh of the panes, a pause, a step or another frame, emptied and rebuilt their tree: it flashed, and everything opened was closed again. A refresh is now merged into the tree (`PropertyTree`): a row is known by its key (a scope's label, a watch's expression, a property's name), the rows that remain keep their node and only those whose value changed are repainted, and an opened object fetches its properties again and merges them; what is open is remembered by its path of keys. On resume the panes keep their rows, greyed, until the next pause, so a step updates them in place; the innermost scope opens the first time, and once closed stays closed. When the debugger detaches, by `detach()` or because the connection closed, the call stack and the Scope pane are emptied and the watches drop their values, keeping their expressions.

`   ` `           ` **Playground: the Documentation button.** The browser playground's link to the documentation was an element of the page laid over its top right corner, above the playground's own windows: it hid the controls of the debugger window's title bar. The link is gone; a **Documentation** button at the right end of the toolbar opens the documentation, in a new tab of the browser (`PlaygroundCheerpJ.openDocumentation`, implemented by the page) or, for the desktop application, in the system's browser (`PlaygroundFrame.onDocumentation` sets how).

`   ` `           ` **Debugger: the panes and the window.** In the debugger panel (`debugger-ui`), a watch's value opens to its properties, like an object of the Scope pane (it was one line, `items: Array(2)`), the two panes sharing their tree (`PropertyTree`); the Scope pane opens the innermost scope of the frame, as Chrome does; the console starts at a seventh of the debugger's height. The playground opens the debugger window at 90% of its width and 7/9 of its height, centered on it.

`   ` `           ` **Debugger: stepping through modules, and the scopes of a paused frame.** Bugs that stopped stepping at the end of the first module of a graph, or showed a module or a script's scopes wrong.

* **Stepping across a module graph.** A step ended when the thread's last script frame returned, and the evaluation of a module graph runs each module's body as calls of its own, twice: once to instantiate it, once to evaluate it. Stepping from the first statement stopped in the first module's instantiation, then ran to the end. A step now goes on from one body to the next, and ends when the outermost evaluation does.
* **What a module runs to instantiate itself** was a stop: the call that makes its environment, and the test that ends the instantiation pass, at the line of the module's first statement. Neither is a stop now, nor the `return` of that pass. And a class declaration was two stops, the class and then its static elements: it is one.
* **The lines of a module.** A module is compiled from a second parse, which counted its lines from the line of the first statement while reading from the start of the source: in a module whose first lines are comments or blank, every statement before the first function was reported that many lines further down, in a stack trace as well as in the debugger. A breakpoint on `export let count = 0;` never hit, the declaration being on another line.
* **Scopes.** The script scope of a frame now lists the top-level `let`, `const` and `class` declarations of scripts, before their `var`s and functions (they are in the global's lexical scope, which the view left out), and a write to one reaches its binding. A module's scope showed an import as an accessor, whose value a frontend had to ask for: it shows the value it reads. And it no longer shows `*default*`, the binding a module keeps an unnamed default export in.

`   ` `           ` **Debugger: the Watch pane.** In the debugger panel (`debugger-ui`), a watch added while paused showed only its expression until the next pause; it is now evaluated at once (`DebugSession.SessionListener` has `watchesChanged()`). A right-click removed a watch at once, and a right-click below the last row removed the last one; it now opens a menu, as in the breakpoint list: Edit and Remove on a row, Add and Remove all anywhere.

`   ` `           ` **Debugger: attaching again, and the playground's Stop.** Bugs that left a debugger unable to attach again, or ended a run that nobody stopped.

* **The WebSocket server.** A client that dropped its socket without a WebSocket close left its connection open for the server, which refused every later client with "Another client is already attached" until it was restarted. And a client that attached right after closing could be refused, the server having answered the close before it marked the connection closed. A new client now waits up to 2 seconds for the previous session to end; a second client while the first is attached is refused as before.
* **The in-process server.** The paused script's thread and the session's sent at the same time, although a transport may be sent to from any thread: the debugger panel mixed the two messages up and dropped both. They are delivered one at a time, as over a socket.
* **The debugger panel.** `DebugSession` handled the events and the close of a previous connection, which run later on its executor, as those of the current one: attaching right after detaching could end detached, or showing a pause of the old connection. And detaching while a connection was being opened did nothing; it now cancels it.
* **The playground's Stop.** Stop interrupted a script paused in the debugger, and an interrupt that arrived as a run ended was kept by the worker thread for the next run (under CheerpJ the next wait throws even with the status cleared, which would end every later debug run at its first pause). Stop now ends a paused script through the debugger alone, and a run consumes any interrupt at its end. And the listener Stop registers to end a script at its next pause stayed registered when the script ended without one, as a script blocked in Java does, and ended the next debug run at its first pause.

`   ` `           ` **Robustness fixes.** Bugs found by the robustness harnesses of [JavascriptPerformance](https://github.com/monflabs/JavascriptPerformance): JavaScriptCore's `JSTests/stress` compared with V8, differential fuzzing against V8, and Jazzer on the parser, the compiler, the regexps and `JSON.parse`. `basic/es6/robustness-fixes.js` holds one case per bug, each printing what V8 prints. How the tests and harnesses are run, and how a finding is read, is in [Robustness testing](doc/nashorn/project/robustness.md).

* **The compiler.** `switch` with a BigInt `case` threw a TypeError at compile time. An array literal with both a spread and a hole (`[...a, , b]`) failed bytecode generation, and so did a parenthesized optional chain as a callee (`(a?.b.c)()`, a tagged template on one), and a `break` out of a `switch` holding a `switch` in a `finally` block (a slot of -1). A call with thousands of arguments, as a tagged template with that many substitutions, now passes them as an array literal the splitter can divide (`SPREAD_ELEMENTS`, read without the iteration protocol), and the split ranges of array literals count the store of each element. A function past the 131,071 program points a call site can encode compiles its remaining expressions without optimistic types, and a function that still exceeds a limit of the class file format throws a `RangeError` instead of an internal error.
* **Wrong results.** `a?.m()` with a nullish `a` threw instead of returning undefined. An inherited setter kept running after its property was deleted from the prototype (the setter's link had no prototype switch points), then threw a `NullPointerException`. `{__proto__: null}`, and any literal with a prototype other than `Object.prototype`, shared the map of the plain literals, so a call site linked for those read `toString` through a null prototype (a `NullPointerException`). A deoptimisation inside an array literal under an optimistic operation (`[x].length >= y--`) resumed with the call's operands where the array was expected. `replace` with the `d` flag built its indices from a matcher left on a failed search. A closure over a `for`-`of` or `for`-`in` binding read `undefined` (or 0) when the loop held a nested such loop whose binding nothing captured: the nested loop took the enclosing loop's scope creator for its own, and made each of its turns a fresh, empty copy of the enclosing scope. `SameValueZero` and `SameValue` compared a flat string with a concatenated one as different (`[s].includes(a + b)`). An accessor and a data property under one key in an object literal, or a spread over an accessor (`{get 0() {}, ...a}`), now end as the later one, in the place of the first: the accessor shadowed the data held in the array, a later data property called the accessor's setter, and a spread threw a TypeError.
* **Optimistic types.** Several operations bounded an operand that was only a guess by the type of a number, so that it loaded without a guard and was converted rather than deoptimized: `obj += 1.5` was `NaN`, `s ^= 5e-324 + f()` added the string `f()` returned, `-f()`, `f()--` and `f()++` threw a TypeError for a BigInt in a test (`if (w--)`), and `-x` and `+x` in a test took the truth of the operand truncated to an int (`if (-0.5)` was false, `-Infinity ? a : b` was `b`). A boolean added to a value that deoptimized the add was resumed as an int (`true + ["q"]` was `"1q"`), since a deoptimisation spills a boolean as an int; it is now boxed for the purpose. A second deoptimisation inside an object literal with a computed key read its locals in another layout from the first (an `ArrayIndexOutOfBoundsException`): as for an array literal, the stack under the literal is stored before the object takes its temporary.
* **More wrong results (the fuzzer's second and third batches).** A call whose result a bitwise operator takes as an int32 (`0 ^ f()`) was narrowed by the conversion for a Java argument, through a saturated long, so `1e29` was -1: it is ToInt32 now. `&&` and `||` under a bitwise operator tested the truth of the left operand after converting it to an int (`["x"] && 3` was falsy, and `0.5` too). `0 * -5` on two int variables was `0`, not `-0`. `{} += undefined` was `NaN`. `BigInt(" \u0000 8")` accepted a NUL as white space, and other strings outside the StringIntegerLiteral grammar (a sign after `0x`, a non-ASCII digit); `Number.isInteger`, `isSafeInteger`, `isFinite` and `isNaN` were true for a BigInt. The iterable of a for-of whose binding is a pattern, or of a `for await`, read an outer binding of a name the head declares, where it must be a ReferenceError (`for (const [x] of [[x]])`). `parseInt` past 2^53 accumulated rounding errors (`parseInt("123456789012345678901234")` was off in the last digit). `join` of an array-like with a huge length (`Array.prototype.join.call({length: Infinity})`) read its absent elements one at a time, 2^29 of them before the string limit: the gaps between the keys the object and its prototypes hold are now counted.
* **Deoptimisation.** The internal binding a destructuring for-of is desugared through had no program point, yet took the iterator's values optimistically: a value that was not an int was resumed at program point -1 (a "duplicate program point" assertion, or a `NullPointerException` on the loop's iterator). It is given a program point of its own. A continuation resumed inside a try block now gives the slots its enclosing catch blocks read their values (a try converts them at its entry, which a continuation does not pass), where the rest of the method read an unset slot (`VerifyError: Bad local variable type`, or an `ArrayIndexOutOfBoundsException`). And a throw from the conversion a continuation does on entry popped, before entering the catch block, the scopes of blocks the try body enters after the continuation point as well as the ones open at it, so the catch block looked its names up from `Object.prototype` (`T is not a function`).
* **The fuzzer's fourth batch.** A boolean argument to `Math.max`, `min`, `abs`, `ceil` or `floor` bound their `long` specializations, whose `java.lang.Long` result is no JavaScript number (`typeof Math.max(81, false)` was `"object"`, and `Math.max(81, false) === 81` false): the `long` specializations are removed. `0 / -4` on int operands was `0`, not `-0`. A getter that redefines a data property written earlier in the same literal (`{name: 1, p: 2, get name() {}}`) moved the key to the end of the own keys; it is redefined where it stands. An array literal whose element type narrowed across a deoptimisation, an element computed generically from an optimistic int that is a `double` once the operand has widened (`[o.a * i++]`), was resumed with the interrupted method's `Object[]` where the rest-of method expected a primitive array (an `IllegalArgumentException`, or a `NullPointerException` for an `int[]`): the continuation converts it. And a symbol dead at the continuation point that an enclosing `finally` saves when it deoptimizes in turn was read from a slot the continuation never set (`VerifyError: Bad local variable type`): its value is taken from the saved slots.
* **The fuzzer's fifth batch.** An assignment to a `const` in its temporal dead zone (`x = 1; const x = 0`, `for (const a of [a--])`) threw the TypeError of an assignment to a constant, where the binding not yet being initialized makes it a ReferenceError first. A boolean added to a guess outside an optimistic `+` - the value of a `throw`, which is loaded as an object - was converted to a number before the guess deoptimized (`throw true + f()` was `"1-0"`). And an optimistic guess bounded by a number loaded without its guard, so a BigInt it turned out to be was converted, and threw its TypeError, before the other operand was evaluated: `BigInt.asUintN(8, x) | (1 >= y)` never read `y`, where an undeclared `y` must be a ReferenceError. The guard is kept for a guess under a bitwise operator beside a non-guess, and for a guess of a double there (a global that held `1.5` before `v = BigInt(3)` deoptimized was guessed a double, and `v ^ v` converted the BigInt), and for a guess in arithmetic done in doubles, optimistic or not (`f() / y++` reads `y` before a BigInt `f()` throws, and so does `(x / y) === o` once the division has deoptimized).
* **The fuzzer's sixth batch.** `concat` spread every proxy, as an array-like read through its `length`, and asked none of them for `Symbol.isConcatSpreadable`: a proxy for an ordinary object is one element, and a proxy's get trap sees the lookup, so it is made for every proxy whether or not a script has installed the symbol. And an instance of a subclass shared the property map of its base class's instances (the base constructor allocated it from the map cached for its own prototype), while an object's map is what stands for its prototype: a call site linked for a base instance took a subclass instance and read an inherited property from the wrong prototype, a `NullPointerException` or `Cannot get default number value` (`String(new A()); 0 / new B()` with `class B extends A`). A subclass instance now has the map the allocator map keeps for that prototype. `JSON.stringify` did not unwrap `Number.prototype`, `String.prototype` and `Boolean.prototype`, which are themselves Number, String and Boolean objects (of `0`, `""` and `false`): each was `{}`, as a value, a `space` argument or an entry of the property list.
* **The fuzzer's seventh batch.** A comma expression or a conditional whose value is an optimistic guess was not a guess itself, so an operator over it dropped the guard and converted a BigInt it turned out to be (`~(0, f())` and `~(c ? f() : 1)` threw a TypeError for a BigInt `f()`): both now count as the guesses their operands are. And a local assigned inside an optional chain past one of its guards (`o?.[k++ ? 1 : 2]`) reached the chain's end typed as the assignment left it on one path and as it was on the short-circuit, whose jump carries no conversion: a later read took the slot the short-circuit never stored (`VerifyError: Bad local variable type`). Such a local is now kept in scope. A rest-of method resuming inside an array literal took over the array the interrupted method was filling with the literal's own element type, which can be narrower than that method's (a product whose operand was a guess is a BigInt-capable object, and a number once the operand has deoptimized), while an element already stored can be `undefined`: the conversion failed (an `IllegalArgumentException`, later an `IllegalStateException`). The literal is an Object array in a rest-of method resuming inside it, which any array the interrupted method built converts to. And a guess typed double lost its guard under `~` as well, bounded by a number - what it already is - so a BigInt it turned out to be threw `Cannot convert a BigInt to a number` (a global deoptimized to a double by `v--`, then `0n`): only an object bound keeps the guard.
* **The fuzzer's eighth batch.** Arithmetic whose result is tested for truth was computed under an int bound, so a non-optimistic division or product was truncated or wrapped before its truth was taken: `1 / 2`, `9 / 0` and `65536 * 65536` tested false in `a / b && c`, a loop condition or a conditional. It is computed in doubles when a test consumes it.
* **The fuzzer's ninth batch.** A negation, `~` or increment of a string assigned to a numeric local was typed as a string under optimistic types, so `w = -("a" + 1)` cast its number result to a `CharSequence` and threw a `ClassCastException`; an object operand now leaves the result Object. And a `slice` past a leading run of holes kept the run, clamped to the start: `[, "a", "b"].slice(1)` had a hole where `"a"` belongs (inherited from upstream). Keeping the arithmetic guard exposed a weakness of resumed methods: an operand evaluated before the deoptimization reaches the rest-of method as an object, and was converted without a guard to the narrower type the rest-of compilation gave it, so `undefined <= (v * 1000 >>> [])` with a string `v` turned `undefined` into 0 and was true. An optimistic operand pending at the continuation point is now typed as its widest type, and recorded so, since a later recompilation that guessed it again could type the operation it feeds as a number while a string sat in the local it initialized. And an array that holds itself joins to the empty string where it recurs, as in every other engine (`a[1] = a; String(a)` overflowed the stack into a `RangeError`), in `join`, `toString` and `toLocaleString`. And `Object.defineProperty` of an element past an array's end filled the indices it skipped instead of leaving them holes: index 0 of `[...[]]` after defining index 1 was a `null` that `0 in a` saw (inherited from upstream). A string compared with a BigInt, loosely or relationally, was trimmed by `String.trim`, which takes a NUL for white space and a no-break space for none, and parsed leniently: `"\u00003" >= 0n` was true and `"\u00a03" == 3n` false. It is read by the StringIntegerLiteral grammar `BigInt()` uses.
* **Java exceptions escaping.** BigInt shifts and powers past the int range threw `ArithmeticException`: they now give V8's results (`0n`, `-1n`, `1n`) or `RangeError: Maximum BigInt size exceeded`. The lexer took a non-ASCII digit (U+0669) for the start of a number and added tokens for it until the heap ran out, and failed an assertion on a source ending inside a `${` substitution.
* **Limits.** A stack overflow is a `RangeError` ("Maximum call stack size exceeded"): what a `catch` binds, and what reaches an embedder when no script catches it, instead of the Java `StackOverflowError`. Strings stop at 2^29 - 24 characters (V8's limit) with `RangeError: Invalid string length`, in concatenation, `padStart`/`padEnd`, `repeat` and `join`, instead of a Java `OutOfMemoryError`.
* **Scalability.** A function of thousands of `let` and `const` bindings: its scope keeps 2,048 of them in fields and the rest in its spill (33,000 overflowed the constant pool of the structure class); replacing a property in a hashed `PropertyHashMap` no longer copies its chronological list (each declaration copied it, O(N^2)); and the call site of a declaration holds its maps weakly, as each declaration of a scope sees a different one. A function of 20,000 `let`s compiles in 1 GB, where 11,000 exhausted 6 GB.

2026.0.0 (2026.09.16)
---------------------
`   ` `           ` **Java access is a library too, and `--no-java` is gone.** `Java`, `JavaImporter`, `Packages` and the package roots `java`/`javax`/`javafx`/`com`/`org`/`edu` are `org.monflabs.nashorn.libs.JavaLibrary`. An engine that was not given it has no way for a script to *name* a Java class.

* `--no-java`, its `-nj` alias, `ScriptEnvironment._no_java` and the builder's `java(boolean)` are removed. The option deleted those properties again after nasgen had written them into every global's map, which is the wrong way round: not installing them is the answer, and saying nothing is now the safe outcome rather than the dangerous one.
* **`ClassFilter` is unaffected** and still decides class by class what `Java.type` may resolve. The two compose: the library decides whether a script can name Java classes at all, the filter decides which. Leaving the library out is not a sandbox on its own - a Java object the embedder puts in the bindings is still a Java object, with its methods reachable.
* The repair for an engine that relied on the default is `.library(new JavaLibrary())`. The repair for a `--no-java` engine is to delete the option.

`   ` `           ` **Nashorn's own globals are a library now.** `print`, `load`, `loadWithNewGlobal`, `readLine`, `readFully`, `JSAdapter` and `__FILE__`/`__DIR__`/`__LINE__` are no longer installed on every realm. They are `org.monflabs.nashorn.libs.NashornLibrary`, contributed to the builder like `fetch` and the timers, and a bare engine has none of them. **This breaks a script that calls `print` on an engine built as before**; the repair is one line, `.library(new NashornLibrary())`.

* An embedder hands a script engine to code it does not control, and every global is surface. Every realm used to carry `load`, which reads files and URLs, whether or not the embedder had a use for it, and taking it away meant deleting properties after the fact. An engine now starts with what ECMAScript defines, and the rest is a decision.
* `exit` and `quit` are not in the library. They call `System.exit`, which is no business of a script embedded in an application, so `Global.addExitBuiltins` holds them and only the shell installs them - on any run, a script file as much as the prompt, since choosing an exit code is what a command line does. `input`/`evalinput` stay the prompt's alone.
* **Java access is unchanged.** `Java`, `Packages`, `JavaImporter` and the package roots are still installed by default and still removed by `--no-java`, a switch that predates this and that embedders already use. Putting them behind the library as well would have given one job two answers.
* The shell and the playground install the library themselves - a command line without `print` is not a command line - and so do the script-test harness and the test262 runner, which needs `print` because the suite's own `doneprintHandle.js` reports through it.

`   ` `           ` **`fetch` has a response timeout.** A request in flight is a pending operation on the realm's event loop, so `eval` returns only when it finishes - and nothing could make it finish. There is no `AbortSignal`, and racing the promise against a timer settles the promise while leaving the request, and the loop, exactly where they were. A server that accepted a connection and then said nothing kept an embedder waiting indefinitely.

* `FetchLibrary` now bounds every request at `DEFAULT_RESPONSE_TIMEOUT`, 30 seconds, matching the client's existing connect timeout. On expiry the promise rejects with a `TypeError` like any other network failure, and the pending operation ends.
* `new FetchLibrary(Duration)` sets a ceiling of your own; `new FetchLibrary(null)` removes it, which is what the WHATWG specification describes and is reasonable for a host that supervises its own requests. The value is bound into the installed builtin, so two engines configured differently do not share one.
* `FetchLibraryTest.aStalledServerDoesNotPinTheEventLoop` pins it against a local server that accepts and never answers - without the ceiling that test does not fail an assertion, it never returns.

`   ` `           ` **Scripting mode and `jjs` are gone.** The `-scripting` option and every syntax and global that hung off it are removed. The backquote exec syntax had already gone to template literals in 2026.0.0, and ECMAScript covers the rest: a template literal is a heredoc with interpolation, `String.raw` is one without, and `//` is a comment everywhere.

* Removed syntax: heredocs (`<<EOF`, `<<<EOF`), `#` line comments, and `${expr}` interpolation inside double-quoted strings.
* Removed globals: `$EXEC` with its `$OUT`/`$ERR`/`$EXIT` result globals and the `CommandExecutor` behind them, `$ENV`, `$OPTIONS`, `$ARG`, and `echo`.
* Removed API: `NashornScriptEngineBuilder.scripting(boolean)` and the parser API's `"-scripting"` option.
* `readLine` and `readFully` were the two genuinely useful pieces and survive as unconditional globals on every realm (`IOFunctions`, installed by `Global.initIOFunctions`), so a shell script need not reach for Java to read a file or a line. `samples/exec.js` shows how to run a process over `ProcessBuilder`.
* The `shell` module - the `jjs` REPL, never published, and the one piece that reached into JDK-internal `jdk.internal.le`/`jdk.internal.ed` and so constrained which JDKs could build the reactor - is deleted. `org.monflabs.nashorn.tools.Shell` in `nashorn-core` runs scripts, reads standard input and has a prompt of its own, and carries the `--std-libraries` switch jjs used to own. The reactor is six modules.

`   ` `           ` **Optimistic types are on by default.** `--optimistic-types` shipped off through 2026.0.0, inherited from upstream 15.x, where the ES2026 engine runs Octane's crypto and navier-stokes about five times and richards about three times slower than it does with them on. With the conformance suite passing in that mode - every execution, the eight Annex B indirect-eval cases the pessimistic run still lists included - the default is flipped. An embedder gets the deoptimising, narrow-typed code without asking, and a run-once script that never gets hot can pass `--optimistic-types=false` (`optimisticTypes(false)` on the builder) to skip the recompiles.

Two things follow the flip:

* Eager compilation needs pessimistic code, so `--lazy-compilation=false` alone now turns optimistic types off rather than failing. Named together with an explicit `--optimistic-types=true` it is still the error it was (`Options.isSet` tells a named option from a defaulted one).
* `Test262Runner` runs the default mode by default, against `test262-expectations.txt`, which lists nothing. `-Dnashorn.test262.optimistic=false` runs the pessimistic slice against `test262-expectations-pessimistic.txt`, where the eight live. CI runs both.

The flip also showed that the core suite's `test-optimistic` execution had only ever run the engine default - `TestFinder` adds an explicit `--optimistic-types=false` for the pessimistic execution and nothing for the other - so it had been a second pessimistic run. It is a real optimistic run now, and its first real run found three more optimistic-only defects, fixed here:

* A `const` bound anew in each turn of a for-of's per-iteration scope could not widen its storage type (a const is neither writable nor configurable, which is what the dual-field type change asked), so a closure over the second turn read `0` for `"x"`.
* `++`/`--` on a `let` read in its temporal dead zone typed the operation `undefined`, which no local can hold (an assertion), where ToNumber makes it a number.
* A value of a hidden class - a Java lambda - answering an optimistic call site was given a `Type` whose name is not a descriptor the JVM accepts.

`   ` `           ` **Performance.** A profile of Octane on the ES2026 engine put a quarter of all samples in the generic arithmetic path - the ES2020 BigInt-aware `ScriptRuntime` operators coerced each Object-typed operand through the whole `ToPrimitive` chain and boxed a `Double` twice - and most allocated bytes in the `char[]` the Joni regexp backend copied from the subject string on every `exec`. Both are fixed: the operators and relationals take a number-box fast path, and a compiled regexp reuses one `char[]` per subject.

Alongside them:

* A lock-free regexp cache keyed by a structured key; the old weak-keyed one mostly missed.
* Geometric spill growth for wide objects, and `useDualFields` resolved once per class.
* String- and symbol-keyed `get` without a double `ToPrimitive`, and no string key built for an array miss.
* One copy fewer per `sort`, and a for-of loop that steps a built-in array iterator directly.
* `Promise.prototype.then` reading the intrinsic `%Promise%` rather than the global property.
* Shared (copy-on-write) block symbol tables across the compilation phases, substring-and-intern identifiers in the lexer, and lock-free named-operation interning in the linker.

Eight perf-gate scripts were added so the gate sees these paths at all. The measured gains, against the previous revision and against OpenJDK Nashorn 15.7, are in `doc/nashorn/internals/performance.md`.

`   ` `           ` **Optimistic types: two fixes, and test262 in that mode.** A deoptimising recompilation that threw left every thread that then called the function waiting forever on `CompiledFunction`'s monitor: the switch point it had invalidated was never replaced, and `notifyAll` was only reached on success. A failed recompile now installs a fresh switch point, always notifies, and the waiters use a bounded wait that honours interruption.

What was throwing: the rest-of method of a function with a block-scoped `for…of` variable was rejected by the JVM ("Invalid index N in LocalVariableTable"). A continuation enters through a jump to its continuation point, so the body before it is dead code that the classfile library patches out, computing `max_locals` from what remains, while local variable entries had been recorded for the whole body (ASM used to grow `max_locals` to fit them). A rest-of method records no local variable table now.

`Test262Runner` takes `-Dnashorn.test262.optimistic=true` to run the ES2026 slice with `--optimistic-types=true`, which it never had. The first such run showed 2038 failing executions against the 8 settled; the families behind them are fixed in this release too:

* A deoptimised module function is re-parsed through the module goal rather than as a script.
* A private member read, a `super` property read, a `super` call, a call with a spread argument and `new.target` - static runtime calls answering an Object - are no longer typed narrower by the optimistic type calculator; they came out as `0`.
* A `BigInt64Array` no longer reports `BigInteger` as an optimistic element type, the type evaluator no longer calls a built-in accessor with the prototype as its receiver, and a BigInt-capable operator beside an optimistic guess takes the object path (whose result is `Object`, whatever the operands).
* A self-modifying store through an index keeps the same stack shape whatever the index's optimistic type, so the rest-of continuation restores it correctly.

A third pass fixed the 198 that were left, so the optimistic run passes every execution - the 8 Annex B indirect-eval cases the pessimistic run still lists included, since a program compiled on demand declares its vars on the global directly. It is compared against its own, empty, `test262-expectations-optimistic.txt`. What that pass fixed:

* A re-parsed program gets back the eager parse's nested-eval flag; a class method's direct `eval` found no `eval`, since the class binding it reached through sat in a bytecode local.
* A lazily skipped class field initialiser keeps an empty body; a class expression in it left private-name bindings behind, tripping `AssignSymbols`.
* A typed array's optimistic element getters never consult the prototype for a canonical numeric index, and a double-typed read of a missing key deoptimises instead of answering `NaN`.
* A bitwise operator on two optimistic int guesses, and `~` on one, keep their guards so a BigInt deoptimises to the BigInt path; the local-variable type pass sees the same guesses the code generator does (`Expression.isOptimisticGuess()`); and `**` evaluates both operands before converting either.
* `??` is typed `Object` whenever an operand is a guess (`undefined ?? undefined` was `0`) and lands on its own type, so `x = a ?? b` and `x += a ?? b` into an int local compile.
* The specialised `push` and `concat` decline a frozen array and `@@isConcatSpreadable`.
* A Proxy's apply result reaches an optimistic call site through the return filter.
* The compile-time type evaluator leaves a `with` scope alone; a Proxy's `has` trap observed it.
* The member access inside `(a?.b)()` is not typed optimistically, and an int remainder that would be `-0` deoptimises.

`basic/es6/optimistic-guess-operands.js` pins them. Each is recorded in `doc/nashorn/internals/performance.md`; flipping the default is now only a warmup-cost decision.

`   ` `           ` **The language target moves to ECMAScript 2026 (ECMA-262, 17th edition).** Everything the 2025 release implemented is unchanged; the seven finished ES2026 additions are layered on top, and the `tc39/test262` slice is retargeted to the 17th edition. `RegExp.escape`, which the finished-proposals list files under 2026, was already shipped in 2025.

`   ` `           ` **`Error.isError`.** `Error.isError(v)` is true exactly for an object with an `[[ErrorData]]` slot - matched here by a trap-free look for the own `nashornException` marker - so it sees a cross-realm error, and is not fooled by a `Proxy` for one, by `Error.prototype`, or by `Object.create(Error.prototype)`.

`   ` `           ` **`Math.sumPrecise`.** `Math.sumPrecise(iterable)` returns the correctly-rounded sum of a sequence of Numbers (a `TypeError` for a non-Number element), computed exactly with `BigDecimal` so a magnitude mix like `[1e20, 1, -1e20]` sums to `1`; `-0`, `NaN` and `±Infinity` follow the spec's start value and short-circuits.

`   ` `           ` **Upsert.** `Map.prototype.getOrInsert`/`getOrInsertComputed` and their `WeakMap` forms return the value already stored under the key, or - on a miss - insert and return `value` (or the callback's result, the callback run only on a miss).

`   ` `           ` **`Iterator.concat`.** `Iterator.concat(...items)` validates each argument up front (an object with a callable `@@iterator`) then returns a lazy iterator helper that yields every value of each iterable in turn, opening each only when reached and closing the current one before advancing.

`   ` `           ` **`Uint8Array` to/from base64 and hex.** `Uint8Array.fromBase64`/`fromHex` and the `toBase64`/`toHex`/`setFromBase64`/`setFromHex` prototype methods, over `java.util.Base64` and `java.util.HexFormat`, honouring the `{alphabet, lastChunkHandling}` and `{omitPadding}` options and returning `{read, written}` from the `set*` forms.

`   ` `           ` **JSON source access and `JSON.rawJSON`.** `JSON.parse`'s reviver is handed a third `context` argument whose `source` property is the exact source text of a primitive still holding the value it was parsed from; `JSON.rawJSON(text)` returns a frozen, null-prototype marker that `JSON.stringify` emits verbatim, and `JSON.isRawJSON` tests it.

`   ` `           ` **`Array.fromAsync`.** `Array.fromAsync(items, mapfn?, thisArg?)` returns a promise for an array built from an async-iterable, a sync-iterable (each value awaited) or an array-like, awaiting each element and each `mapfn` result and closing the async iterator on an abrupt completion. It is event-loop-gated, like the other asynchronous entry points.

`   ` `           ` **Conformance.** `Test262Selector` moves the boundary from ES2025 to ES2026 by naming the seven new `features:` tags; Temporal, explicit resource management, `Atomics.pause` and import defer are ES2027 and stay out of scope. The settled failures return to the eight carried-over Annex B indirect-eval cases, with no performance regression. A general fix along the way, recorded with the rest in `doc/CONFORMANCE.md`: a Symbol this-value is now boxed for a sloppy function, as `ToObject` requires.

`   ` `           ` **Documentation and playground.** The guide, the conformance document and the change-from-upstream summary are updated for the 17th edition, and the playground gains an `ES2026` sample category - one runnable sample per feature - run headlessly by the build.

15.0 (2020.11.07)
-----------------
[`#3`](https://github.com/openjdk/nashorn/pull/3) [`JDK-8256506`](https://bugs.openjdk.java.net/browse/JDK-8256506) Create a standalone version of Nashorn for Java 15+

15.1 (2020.12.23)
-----------------
[`#5`](https://github.com/openjdk/nashorn/pull/5) [`JDK-8258147`](https://bugs.openjdk.java.net/browse/JDK-8258147) Modernize Nashorn code

[`#6`](https://github.com/openjdk/nashorn/pull/6) [`JDK-8233195`](https://bugs.openjdk.java.net/browse/JDK-8233195) Don't hoist block-scoped variables from dead code

[`#7`](https://github.com/openjdk/nashorn/pull/7) [`JDK-8244586`](https://bugs.openjdk.java.net/browse/JDK-8244586) Opportunistic type evaluation should gracefully handle undefined lets and consts

[`#8`](https://github.com/openjdk/nashorn/pull/8) [`JDK-8240299`](https://bugs.openjdk.java.net/browse/JDK-8240299) A possible bug about Object.setPrototypeOf()

[`#9`](https://github.com/openjdk/nashorn/pull/9) [`JDK-8258216`](https://bugs.openjdk.java.net/browse/JDK-8258216) Allow Nashorn to operate when not loaded as a JPMS module

15.1.1 (2020.12.30)
-------------------
[`#10`](https://github.com/openjdk/nashorn/pull/10) [`JDK-8258749`](https://bugs.openjdk.java.net/browse/JDK-8258749) Remove Dynalink tests from Standalone Nashorn

[`#11`](https://github.com/openjdk/nashorn/pull/11) [`JDK-8258787`](https://bugs.openjdk.java.net/browse/JDK-8258787) ScriptEngineFactory.getOutputStatement neither quotes nor escapes its argument

[`#12`](https://github.com/openjdk/nashorn/pull/12) [`JDK-8240298`](https://bugs.openjdk.java.net/browse/JDK-8240298) Array.prototype.pop, push, and reverse didn't call ToObject on their argument

15.2 (2021.02.13)
-----------------
No code changes, but the artifacts published on Maven Central are now compiled with Java 11 instead of Java 15. It is thus possible to use them with projects targeting Java 11+.

15.3 (2021.06.29)
-----------------
[`#13`](https://github.com/openjdk/nashorn/pull/13) [`JDK-8263910`](https://bugs.openjdk.java.net/browse/JDK-8263910) Java.extend throws java.lang.ClassFormatError

[`#14`](https://github.com/openjdk/nashorn/pull/14) [`JDK-8265691`](https://bugs.openjdk.java.net/browse/JDK-8265691) Some Object constructor methods aren't ES6 compliant

[`#15`](https://github.com/openjdk/nashorn/pull/15) [`JDK-8261926`](https://bugs.openjdk.java.net/browse/JDK-8261926) Attempt to access property/element of a Java method results in AssertionError: unknown call type

[`#16`](https://github.com/openjdk/nashorn/pull/16) [`JDK-8269602`](https://bugs.openjdk.java.net/browse/JDK-8269602) Gracefully handle absence of Unsafe.defineAnonymousClass

`   ` `           ` The engine now reports its name as `OpenJDK Nashorn`.

15.4 (2022.04.27)
-----------------
[`#17`](https://github.com/openjdk/nashorn/pull/17) [`JDK-8283339`](https://bugs.openjdk.java.net/browse/JDK-8283339) TypeError: undefined is not an Object after JDK-8240299

15.5 (2024.12.15 - DO NOT USE, IT IS BROKEN)
-----------------
[`#18`](https://github.com/openjdk/nashorn/pull/18) [`JDK-8294560`](https://bugs.openjdk.java.net/browse/JDK-8294560) assertion raised in newBuiltinSwitchPoint

[`#19`](https://github.com/openjdk/nashorn/pull/19) [`JDK-8343449`](https://bugs.openjdk.java.net/browse/JDK-8343449) Nashorn method handle debug logging breaks with log4j-jul

15.6 (2024.12.25)
-----------------
[`#20`](https://github.com/openjdk/nashorn/pull/20) [`JDK-8346302`](https://bugs.openjdk.java.net/browse/JDK-8346302) Fix logging breaking Nashorn initialization

15.7 (2024.12.25)
-----------------
[`#21`](https://github.com/openjdk/nashorn/pull/21) [`JDK-8346848`](https://bugs.openjdk.java.net/browse/JDK-8346848) Eliminate compilation warnings with Java 21

[`#22`](https://github.com/openjdk/nashorn/pull/22) [`JDK-8347015`](https://bugs.openjdk.java.net/browse/JDK-8347015) Remove support for Security Manager in Nashorn

[`#23`](https://github.com/openjdk/nashorn/pull/23) [`JDK-8348033`](https://bugs.openjdk.java.net/browse/JDK-8348033) Tidy Nashorn code

[`#25`](https://github.com/openjdk/nashorn/pull/25) [`JDK-8349687`](https://bugs.openjdk.java.net/browse/JDK-8349687) Some more tidying of Nashorn codebase

[`#26`](https://github.com/openjdk/nashorn/pull/26) `           ` Correct assert in `ForOfLoopTreeImpl.java`

`   ` `           ` License in the POM has been updated to SPDX-compliant string `GNU General Public License v2.0 w/Classpath exception`.

2025.0.1 (2026.09.08)
---------------------
`   ` `           ` **The eight ES2025 test262 corners that 2025.0.0 left settled are fixed**, so the slice returns to the eight carried-over Annex B indirect-eval cases with no ES2025 corner remaining. `Object.prototype.toString` on a built-in iterator whose `@@toStringTag` has been removed now reads `"[object Object]"` (an iterator instance is matched by type, where the `builtinTag` switch had only the space-less prototype class name); `%Iterator.prototype%`'s `@@toStringTag` and `constructor` are hand-installed accessors on the shared prototype, so a `SetterThatIgnoresPrototypeProperties` sees the assignment's receiver; `Iterator.from` on a primitive string runs the `@@iterator` getter with the primitive as `this` (GetV), while an object still uses an ordinary `[[Get]]` so a proxy's traps fire; `%WrapForValidIteratorPrototype%.return` returns the wrapped iterator's own `return` result; and a same-type `Float16Array` `set` copies the raw bytes, preserving a NaN's payload (`Float16Array` also now reports `isFloatArray`).

`   ` `           ` **Four Chrome DevTools Protocol debugger fixes.**

* A client attaching after a thread already paused (say, after `pauseOnStart` froze the script) now learns it is paused. `Debugger.currentPause()` is the durable counterpart to the fire-once `paused` event, replayed through the session's own handler on `Debugger.enable`, and the client no longer clobbers the replayed pause back to "running".
* A `debugger` statement pauses with the CDP reason `"debuggerStatement"`.
* The Sources panel no longer drops the execution-line highlight when it arrives before the asynchronous `getScriptSource` resolves.
* The client is told when the debugged run finishes. A new `DebugListener.executionFinished()`, fired once from the outermost script's `finally` when the run actually paused, closes the connection the way a real inspector does when the process exits.

2025.0.0 (2026.09.08)
---------------------
`   ` `           ` **The language target moves to ECMAScript 2025 (ECMA-262, 16th edition).** Everything the 2024 release implemented is unchanged; the ES2025 additions are layered on top, and the `tc39/test262` slice is retargeted to the 16th edition.

`   ` `           ` **Iterator helpers.** A new `Iterator` global - abstract (calling it, or `new Iterator()` directly, is a `TypeError`; only a subclass may construct), its `.prototype` the shared `%IteratorPrototype%` so every built-in iterator inherits the helpers. `Iterator.from(o)` adapts any iterable or iterator (and a string) into one that does; `map`, `filter`, `take`, `drop` and `flatMap` return a lazy iterator helper, and `reduce`, `toArray`, `forEach`, `some`, `every` and `find` consume eagerly. A helper is a generator that rejects re-entry while it is running.

`   ` `           ` **`Set` methods.** `union`, `intersection`, `difference`, `symmetricDifference`, `isSubsetOf`, `isSupersetOf` and `isDisjointFrom`, each over a GetSetRecord of the other argument's `size`, `has` and `keys` (a `RangeError` for a negative or NaN size), preserving insertion order and closing the other set's iterator on an early return.

`   ` `           ` **`Float16Array`.** The IEEE binary16 typed array (`BYTES_PER_ELEMENT` 2), with `Math.f16round` and the `DataView` `getFloat16`/`setFloat16` accessors. A `double` is rounded to binary16 through a round-to-odd intermediate, so a value just above the half-precision subnormal boundary does not double-round to zero.

`   ` `           ` **`RegExp.escape`.** `RegExp.escape(s)` returns a string that matches `s` literally, escaping the first character if it is alphanumeric and every syntax character, whitespace and other punctuator, per 22.2.5.2.

`   ` `           ` **`Promise.try`.** `Promise.try(fn, ...args)` runs `fn` synchronously and returns a promise of its result, rejecting with anything it throws - the promise the callback would itself return is not re-wrapped.

`   ` `           ` **RegExp pattern modifiers.** `(?ims-ims:…)` (and the `(?ims:…)` / `(?-ims:…)` forms) turn `i`/`m`/`s` on or off for a subexpression; only those three flags, no duplicate within a set, and the added and removed sets disjoint. The header maps onto `java.util.regex`'s inline-flag groups, so a modifier-bearing pattern compiles with the JDK engine (the bundled Joni has no inline flags), like the `u`/`v` flags. A handful of dotAll/multiline/`\w`/`\P` cases where the JDK backend's flavour diverges from ES are held out.

`   ` `           ` **Duplicate named capture groups.** The same `(?<name>…)` name may appear on groups in disjoint alternatives (a duplicate within one alternative is still a `SyntaxError`); the name maps to the list of capture indices, and `.groups`, `.indices` and a `$<name>` replacement resolve to whichever group participated. A `\k<name>` backreference to a duplicated name is the one JDK-backend limit held out.

`   ` `           ` **Import attributes and JSON modules.** A `with { key: "value", … }` clause after a module specifier - on a static `import`/`export … from`, and as the second argument of a dynamic `import(specifier, options)` - carries import attributes (a duplicate key is an early `SyntaxError`; the options bag is processed in `EvaluateImportCall` order, so a non-object, a non-string value or a throwing getter rejects the import promise). A `type: "json"` attribute loads the resolved file as a JSON module: a values-backed record with a single `default` export holding the parsed value, keyed distinctly in the module registry so the same file imported as JavaScript stays a separate record and every JSON import of it shares one parsed object. Invalid JSON is the `SyntaxError` `JSON.parse` makes, thrown at link time; any other type is an unsupported-type `TypeError`.

`   ` `           ` **Conformance.** `Test262Selector` moves the boundary from ES2024 to ES2025. Of the ~78,000 selected executions, the settled failures are **24**: the 8 carried-over Annex B indirect-eval cases, and 16 (8 tests, strict and sloppy) ES2025 JDK-backend and engine corners.

Those 8 tests are `Iterator.from`'s `@@iterator` this-binding for a primitive string, its return-method call sequence, the symbol-keyed `@@toStringTag` redefinition corner (shared with the four `Object.prototype.toString` built-in-iterator cases), and `Float16Array` bit-precision (a NaN's bit pattern through a same-type `set`). No performance regression. `doc/CONFORMANCE.md` records all of it.

`   ` `           ` **Documentation and playground.** The guide, the conformance document and the change-from-upstream summary are updated for the 16th edition, and the playground gains an `ES2025` sample category - one runnable sample per feature - run headlessly by the build.

2024.0.0 (2026.09.07)
---------------------
`   ` `           ` **The language target moves to ECMAScript 2024 (ECMA-262, 15th edition).** Everything the 2023 release implemented is unchanged; the ES2024 additions are layered on top, and the `tc39/test262` slice is retargeted to the 15th edition.

`   ` `           ` **Array and Map grouping.** `Object.groupBy(items, callback)` returns a null-prototype object and `Map.groupBy(items, callback)` a `Map`, each keyed by what the callback returns for an element (`SameValueZero` keys for the `Map`).

`   ` `           ` **`Promise.withResolvers`.** Returns `{ promise, resolve, reject }` - a promise and the two functions that settle it, without the executor-closure dance.

`   ` `           ` **Well-formed Unicode strings.** `String.prototype.isWellFormed` reports whether a string has no lone surrogate, and `toWellFormed` returns a copy with each lone surrogate replaced by U+FFFD.

`   ` `           ` **Resizable and growable ArrayBuffers.** `new ArrayBuffer(n, { maxByteLength })` is resizable (`resize`, `resizable`, `maxByteLength`), `new SharedArrayBuffer(n, { maxByteLength })` growable (`grow`, `growable`); `ArrayBuffer.prototype.transfer`/`transferToFixedLength` move the bytes to a new buffer and detach the old one (`detached`). A length-tracking view (one built with no explicit length) follows its buffer; a fixed-length view a shrink pushes past the end reads as out of bounds. Views are rebuilt over the same, never-moved storage on a resize, so an ordinary fixed buffer's element path is untouched.

`   ` `           ` **`Atomics.waitAsync`.** The non-blocking companion to `Atomics.wait`, over a shared buffer: it answers `{ async, value }` straight away - `async` false with an outcome string when the wait would not block, otherwise a promise that settles with `"ok"` on a notify or `"timed-out"` when a finite timeout runs out. Its timeout resolves the promise as a promise job (a microtask), so a script polling on a promise chain cannot starve it.

`   ` `           ` **RegExp `v` flag (`unicodeSets`).** Unicode (code-point) mode with the class-set grammar in character classes - nested classes, the union / intersection (`&&`) / difference (`--`) operators, ranges and `\q{...}` string literals - transcribed to what the JDK regex engine accepts; `u` and `v` are mutually exclusive, and the `unicodeSets` accessor and a `v` in `flags` join the others. Two shapes the JDK engine cannot express - a `\q{...}` with a multi-character string, and `\p{...}` properties of strings (RGI_Emoji and its kin) - are a syntax error and held out of the conformance gate, as the ES2018 property-escape data limits already are.

`   ` `           ` **Conformance.** `Test262Selector` moves the boundary from ES2023 to ES2024. Of the ~76,000 selected executions, the settled failures are **8** — all of them the carried-over Annex B indirect-eval cases; no ES2024 corner remains.

* Fixed: the generic-`Array`-method-on-a-resized-typed-array corners.
* Fixed: the typed-array out-of-bounds element-access corners — a canonical numeric index never consulting the prototype, and a resizable-buffer write coercing its value before re-checking bounds, both gated off the fixed-buffer hot path.
* Fixed: the top-level-await `rejection-order` case, settling rejections leaf-to-root.
* Held out: the two `v`-flag string-set shapes the JDK regex backend cannot express.

No performance regression. `doc/CONFORMANCE.md` records all of it.

`   ` `           ` **Documentation and playground.** The guide, the conformance document and the change-from-upstream summary are updated for the 15th edition, and the playground gains an `ES2024` sample category - one runnable sample per feature - run headlessly by the build.

2023.0.1 (2026.09.07)
---------------------
`   ` `           ` **The event loop is now optional, and off by default.** The per-realm event loop that backs every asynchronous capability - `Promise`, `async`/`await`, async generators, `setTimeout` and its kin, `queueMicrotask`, `fetch`, and a `FinalizationRegistry`'s cleanup - is enabled with `NashornScriptEngineBuilder.eventLoop(true)` (or the `--event-loop` option).

* With it off, each of those throws a `TypeError` where it is used, rather than scheduling work nothing would run - the right default for a purely synchronous embedder whose scripts never wait.
* A plain (non-async) module still evaluates synchronously.
* `jjs` turns the loop on alongside its standard libraries; the tests turn it on centrally.

`   ` `           ` **Conformance: the settled test262 failures drop from 92 to 8.** All eight remaining are the carried-over Annex B indirect-eval cases; no ES2022 or ES2023 corner is left. Fixed: direct `eval`'s ES2022 early errors (an eval naming `arguments` in a field initializer, or a private member the caller's environment does not hold, is now a parse-time `SyntaxError`); the two `#x in obj` grammar corners; `new await` at a module top level; and an asynchronous-cycle fulfilment order (the 2025 InnerModuleEvaluation erratum).

`   ` `           ` **The splitter now divides a block of lexical (`let`/`const`) declarations across sub-methods.** A class spelling thousands of private names, or any large `const`/`let` block, no longer overflows the JVM's 64KB method limit and fails to compile - a declaration moved into a split binds in the real block that was split, forced into scope so the split methods reach it. This clears the eighteen exhaustive Unicode identifier tests (the four keyed to Unicode 17.0.0 are held out, JDK 25 being Unicode 16). No performance regression.

2023.0.0 (2026.09.07)
---------------------
`   ` `           ` **The language target moves to ECMAScript 2023 (ECMA-262, 14th edition).** Everything the 2022 release implemented is unchanged; the four ES2023 additions are layered on top, and the `tc39/test262` slice is retargeted to the 14th edition.

`   ` `           ` **Array find from last.** `Array.prototype.findLast` and `findLastIndex` (and the `%TypedArray%` forms) - `find`/`findIndex` scanning from the last element towards the first, holes seen as undefined.

`   ` `           ` **Change Array by copy.** The non-mutating `Array.prototype.toReversed`, `toSorted`, `toSpliced` and `with`, and the `%TypedArray%` forms `toReversed`, `toSorted` and `with` (a typed array has no `toSpliced`). Each returns a new array and leaves the receiver untouched; the Array versions build a dense result (no `@@species`), `with` takes a relative index and throws `RangeError` out of range rather than clamping, and the typed-array copies are same-type (`TypedArrayCreateSameType`). `findLast`/`findLastIndex`/`toReversed`/`toSorted`/`toSpliced` join `Array.prototype[@@unscopables]`.

`   ` `           ` **Hashbang grammar.** A `#!` at the very start of a script or module is a single-line comment (a shebang line), in every goal and whether or not `-scripting` is on; away from the start, `#` is still a private-class-member name.

`   ` `           ` **Symbols as WeakMap keys.** A non-registered `Symbol` may now be a `WeakMap`/`WeakSet` key and a `WeakRef`/`FinalizationRegistry` target; a registered symbol (from `Symbol.for`) and every other primitive stay a `TypeError`. A shared `CanBeHeldWeakly` check replaces the old plain not-an-object guard across the weak collections.

`   ` `           ` **Conformance.** `Test262Selector` moves the boundary from ES2022 to ES2023. Of the 74,600 selected executions, **92** fail - unchanged from 2022.0.0 (the 8 Annex B indirect-eval cases and the 84 ES2022 corners), since no ES2023 feature introduced a new one. No performance regression; `doc/CONFORMANCE.md` records all of it.

`   ` `           ` **Documentation and playground.** The guide, the conformance document and the change-from-upstream summary are updated for the 14th edition, and the playground gains an `ES2023` sample category - one runnable sample per feature - run headlessly by the build.

2022.0.0 (2026.09.07)
---------------------
`   ` `           ` **The language target moves to ECMAScript 2022 (ECMA-262, 13th edition).** Everything the 2021 release implemented is unchanged; the ES2022 additions are layered on top, and the `tc39/test262` slice is retargeted to the 13th edition.

`   ` `           ` **`Array`/`String`/`%TypedArray%`.prototype.`at`.** Index access that accepts a negative index counting from the end (`[-1]` is the last element); out of range is `undefined`.

`   ` `           ` **`Object.hasOwn`.** A robust own-property test that works where `obj.hasOwnProperty` cannot - a null-prototype object, or one that redefined `hasOwnProperty`.

`   ` `           ` **`Error` `cause`.** Every `Error` constructor takes an options object with a `cause`, installed as a non-enumerable own property, so a wrapping error keeps the one it wrapped reachable.

`   ` `           ` **RegExp match indices (the `d` flag).** A match result carries an `indices` array of `[start, end]` offsets for the whole match and each capture group (with an `indices.groups` for named groups), gated strictly behind the flag so an ordinary match is unchanged. Works under both the JDK and Joni backends.

`   ` `           ` **Class fields and static initializer blocks.** Public and `static` fields, with computed keys evaluated once in source order and per-instance initializers bound to `this`; `static { ... }` blocks that run once at class definition. Field initializers and static blocks compile as synthetic methods that reparse from source, so lazy on-demand compilation reaches them.

`   ` `           ` **Private class members.** `#x` fields, methods and accessors, their `static` forms, and the ergonomic `#x in obj` brand check. A private name is resolved by ordinary lexical scoping (a synthetic `const` per class body holding a fresh private name), and each object's private elements live in a per-object store held apart from the property map - so they are invisible to `Object.keys`, `JSON.stringify`, `for`-`in`, proxies and every other form of reflection, and are never on the prototype chain.

`   ` `           ` **Top-level `await`.** `await` and `for await` at a module's top level, which makes the module asynchronously evaluated. `ModuleRecord.evaluate` is rewritten into the ES2022 asynchronous-evaluation algorithm (strongly-connected-component tracking, `ExecuteAsyncModule`, fulfilment/rejection propagation to waiting parents); a module with top-level await runs its body on a virtual thread over the existing `AsyncSupport` driver, instantiation stays synchronous, and dynamic `import()` chains on the module's evaluation promise. The embedder keeps its synchronous throw-on-error contract.

`   ` `           ` **Conformance.** `Test262Selector` moves the boundary from ES2021 to ES2022. Of the 74,069 selected executions, **92** fail: the 8 carried-over Annex B indirect-eval cases, plus 84 documented ES2022 corners.

The 84 are:

* Direct `eval` not validating the no-`arguments` or enclosing private environment at parse. Private names resolve lexically at run time instead, so they are correctly visible to a direct eval.
* Two `#x in` grammar edges.
* Eighteen exhaustive Unicode identifier tests, which spell thousands of distinct private names in one class and overflow the JVM's 64KB method limit.
* Two top-level-await corners: `new await`, and one async-cycle fulfilment-order erratum.

No performance regression. `doc/CONFORMANCE.md` records all of it.

`   ` `           ` **Documentation and playground.** The guide, the conformance document and the change-from-upstream summary are updated for the 13th edition, and the playground gains an `ES2022` sample category - one runnable sample per feature - run headlessly by the build.

2021.0.0 (2026.09.06)
---------------------
`   ` `           ` **The language target moves to ECMAScript 2021 (ECMA-262, 12th edition).** Everything the 2020 release implemented is unchanged; the ES2021 additions are layered on top, and the `tc39/test262` slice is retargeted to the 12th edition.

`   ` `           ` **`String.prototype.replaceAll`.** Replaces every non-overlapping occurrence (where a string-search `replace` replaced only the first), with the `$&`/`` $` ``/`$'`/`$$` substitution patterns and function replacers; a RegExp search must be global or it is a `TypeError`.

`   ` `           ` **`Promise.any` and `AggregateError`.** `Promise.any` fulfils with the first input to fulfil and rejects only if all reject, with an `AggregateError` gathering the reasons. (Both were built during the Promise work; this edition brings them into the conformance slice, and hardens `AggregateError`'s error iteration to the specified `IterableToList`.)

`   ` `           ` **Logical assignment `&&=` `||=` `??=`.** Short-circuiting assignment: the right-hand side, and any setter, runs only when the operator does not short-circuit; a member/index target's base is evaluated once. Desugared to `a <op> (a = b)` so it reuses the existing short-circuit and assignment codegen.

`   ` `           ` **Numeric separators.** A single `_` may sit between two digits of any numeric literal - decimal, hex, octal, binary, fraction, exponent, and BigInt - as a readability aid; a misplaced separator is an early `SyntaxError`.

`   ` `           ` **`WeakRef` and `FinalizationRegistry`.** Native over `java.lang.ref`: `WeakRef` holds an object weakly (`deref()`), and `FinalizationRegistry` (`register`/`unregister`) runs a cleanup callback - posted onto the realm's event loop by a shared reaper - after a registered target is collected. Timing is collector-driven and best-effort.

`   ` `           ` **Conformance.** `Test262Selector` moves the boundary from ES2020 to ES2021. Of the 63,808 selected executions, **25** fail - unchanged from 2020.0.0 (the 8 Annex B indirect-eval cases and the 17 documented ES2020 corners); no ES2021 feature introduced a new one. `doc/CONFORMANCE.md` records all of it.

`   ` `           ` **Documentation and playground.** The guide, the conformance document and the change-from-upstream summary are updated for the 12th edition, and the playground gains an `ES2021` sample category - one runnable sample per feature - run headlessly by the build.

2020.0.0 (2026.09.06)
---------------------
`   ` `           ` **The language target moves to ECMAScript 2020 (ECMA-262, 11th edition).** Everything the 2019 release implemented is unchanged; the ES2020 additions are layered on top, and the `tc39/test262` slice is retargeted to the 11th edition.

`   ` `           ` **Nullish coalescing (`??`) and optional chaining (`?.`, `?.[]`, `?.()`).** `a ?? b` defaults only on `null`/`undefined` (not on `0`/`''`/`false`); `a?.b` short-circuits a whole access/call chain to `undefined` when a link is nullish. The two combine, and `??` may not be mixed with `&&`/`||` without parentheses (an early error).

`   ` `           ` **`String.prototype.matchAll` and `Symbol.matchAll`.** An iterator over every match of a global regexp, each a full match object with capture and named groups, dispatched through the well-known `@@matchAll`.

`   ` `           ` **Module additions.** `export * as ns from './m.js'` (namespace re-export), dynamic `import()` (a runtime, promise-returning, computed-specifier import), and `import.meta` (`import.meta.url`).

`   ` `           ` **`globalThis`, `Promise.allSettled`, and the specified `for`-`in` enumeration order.**

`   ` `           ` **BigInt.** The arbitrary-precision integer primitive: `1n` literals, `typeof "bigint"`, all the operators (BigInt-in/BigInt-out, no implicit mixing with Number), equality and relational comparison with Numbers, `BigInt()`/`Number()` conversions, `BigInt.asIntN`/`asUintN`, `++`/`--` and the compound assignments, BigInt property keys, and `JSON.stringify` rejection (with `toJSON` honoured). It is a real `BigInteger`-backed primitive threaded through the type lattice, the operator runtime and the optimistic-typing codegen - not a library object.

`   ` `           ` **`BigInt64Array` / `BigUint64Array`.** The two 64-bit BigInt typed arrays, integrated with the whole `%TypedArray%` method set, plus the `DataView` `getBigInt64`/`getBigUint64`/`setBigInt64`/`setBigUint64` accessors and `Atomics` (`add`/`and`/`or`/`sub`/`xor`/`exchange`/`compareExchange`/`load`/`store`/`wait`/`notify`) over them.

`   ` `           ` **Conformance.** `Test262Selector` moves the boundary from ES2019 to ES2020. Of the 62,890 selected executions, **25** fail: the 8 carried-over Annex B indirect-eval cases, plus 17 documented ES2020 corners (a wrapped-BigInt object used as a bitwise operand read from a call, the parenthesised optional-chain-then-call `this` binding, a circular-module dynamic-import order case, and the `toJSON` primitive-receiver identity). `doc/CONFORMANCE.md` records all of it.

`   ` `           ` **Documentation and playground.** The guide, the conformance document and the change-from-upstream summary are updated for the 11th edition, and the playground gains an `ES2020` sample category - one runnable sample per feature - run headlessly by the build like the rest.

2019.0.0 (2026.09.05)
---------------------
`   ` `           ` **The language target moves to ECMAScript 2019 (ECMA-262, 10th edition).** Everything the 2018 release implemented is unchanged; the ES2019 additions are layered on top, and the `tc39/test262` slice is retargeted to the 10th edition.

`   ` `           ` **`Array.prototype.flat` / `flatMap`.** `flat(depth = 1)` flattens nested arrays up to a depth (`Infinity` for all the way down), skipping holes; `flatMap` maps then flattens one level in a single pass. Both are added to `Array.prototype[@@unscopables]`.

`   ` `           ` **`Object.fromEntries`.** The inverse of `Object.entries`: any iterable of `[key, value]` pairs - an array of pairs, or a `Map` - becomes a plain object, each pair defined as an own enumerable data property.

`   ` `           ` **`String.prototype.trimStart` / `trimEnd`.** The standard one-sided trims; the long-shipped `trimLeft`/`trimRight` become Annex B aliases bound to the very same function objects (B.2.3), and are removed with the rest of Annex B under `--annexB=false`.

`   ` `           ` **`Symbol.prototype.description`.** A nullable accessor for a symbol's description: `Symbol('x').description` is `'x'`, `Symbol().description` is `undefined` (distinct from `Symbol('').description`, `''`), and well-known symbols report their spec name. The runtime `Symbol` gained a description distinct from its display name; `toString` is unchanged. A latent bug this exposed is fixed too: `PrimitiveLookup` no longer constant-folds an accessor read on a primitive to the value it produced at link time, which had made every symbol read as the first one seen at a call site.

`   ` `           ` **Optional catch binding.** A catch clause may omit its parameter - `catch { … }` - binding nothing. The parser, IR, symbol assignment, local-variable typing, codegen, the debug JSON writer and the tree API all tolerate the absent binding; the parenthesised form (condition extension included) is unchanged.

`   ` `           ` **JSON revisions.** `JSON.stringify` now escapes a lone surrogate as `\uXXXX`, so its output is always well-formed UTF-16 (a valid pair still passes through raw); and U+2028/U+2029 may appear unescaped inside a string literal (the JSON superset), the string scan stopping only on a raw CR/LF. `Array.prototype.sort`, already a stable TimSort, meets the now-normative stability guarantee, and the `Function.prototype.toString` verbatim-source revision was already satisfied.

`   ` `           ` **Conformance.** `Test262Selector` moves the boundary from ES2018 to ES2019: the ten ES2019 feature tags are recognised and the now-in-scope ES2019 tests dropped from the deny lists. Of the 59,074 selected executions, **8** fail, unchanged from 2018.0.0 - the Annex B indirect-eval "existing var update" cases, a documented eval-scope-merge divergence. `doc/CONFORMANCE.md` records all of it.

`   ` `           ` **Documentation and playground.** The guide, the conformance document and the change-from-upstream summary are updated for the 10th edition, and the playground gains an `ES2019` sample category - one runnable sample per feature - run headlessly by the build like the rest.

2018.0.0 (2026.09.05)
---------------------
`   ` `           ` **The language target moves to ECMAScript 2018 (ECMA-262, 9th edition).** Everything the 2017 release implemented is unchanged; ES2018 is added on top, and the `tc39/test262` slice is retargeted to the 9th edition.

`   ` `           ` **Object rest and spread.** `{ ...source }` in an object literal copies a source's own enumerable properties (string- and symbol-keyed), and `const { a, ...rest } = o` gathers the remainder in destructuring. The non-spread object-literal path is byte-for-byte unchanged, so the `properties` benchmark does not move.

`   ` `           ` **Async iteration.** `async function*` is now a distinct function kind - an async generator that may both `yield` and `await` - whose `next`/`return`/`throw` return promises, driven by a new `AsyncGeneratorSupport` that fuses the generator handoff with the async promise driver on one virtual thread. `for await (x of source)` consumes an async iterator, adapting a synchronous iterable through `%AsyncFromSyncIteratorPrototype%`; `yield*` delegates over an async iterable; and `Symbol.asyncIterator` is registered, with `%AsyncIteratorPrototype%` the shared parent of the async-generator and async-from-sync prototypes. The existing generator and async paths are untouched.

`   ` `           ` **`Promise.prototype.finally`** was already present and is now part of the claimed edition.

`   ` `           ` **Template literal revision.** An invalid escape sequence in a *tagged* template no longer throws a `SyntaxError`: that element's cooked value becomes `undefined` while `raw` keeps the text, so a tag may define its own escape language. An untagged template still throws.

`   ` `           ` **RegExp: `s`, named groups, lookbehind, property escapes.**

* The `s` (dotAll) flag makes `.` match line terminators (`re.dotAll`, in `flags`).
* Named capture groups - `(?<name>…)`, `\k<name>`, the `.groups` object on a match, and `$<name>` in `replace()` - are collected at scan time and threaded through whichever backend compiles the pattern.
* Lookbehind assertions `(?<=…)`/`(?<!…)` pass through.
* Unicode property escapes `\p{…}`/`\P{…}` under `/u` translate the ES property names and aliases (General_Category, Script) to the JDK engine.

Two substrate limits are documented rather than worked around: patterns neither backend can compile with ES semantics (unbounded lookbehind, open-group backreferences, a subclassable `exec`), and the `\p{…}` binary properties and `Script_Extensions`, which need a bundled Unicode Character Database the JDK does not expose.

`   ` `           ` **Conformance.** `Test262Selector` moves the ES2017→ES2018 boundary: the async-generator directories are back in scope, the ES2018 feature tags are recognised, and the RegExp substrate limits and the exhaustive property-escape data (keyed to a Unicode newer than the JDK's) are held out with recorded reasons.

Async iteration was then taken from a large set of edge-case failures down to a handful:

* The `%AsyncGeneratorFunction%` constructor intrinsic, and async-generator brand checks that reject rather than throw.
* An early error for `await`/`yield` in a non-arrow parameter initializer.
* The `%AsyncFromSyncIterator%` adaptor's exact `next`/`return`/`throw` and iterator-close semantics, with the sync `next` fetched once.
* `for await` iterator-close on an abrupt completion, and `async` as a for-await binding.
* `return()`'s AwaitReturn across every generator state, and `yield*` no longer unwrapping a delegated promise.

The last of it was microtask-tick exactness. Async completion is now delivered as an ordinary FIFO microtask by making only the event-loop thread drain the job queue - a generator/async body's own virtual thread never does - so the async-generator tick tests pass.

Of the 58,803 selected executions, **8** fail, all of one shape and named in the expectations file: the Annex B indirect-eval "existing var update" cases carried over from 2017, a documented eval-scope-merge divergence. `doc/CONFORMANCE.md` records all of it.

`   ` `           ` **Documentation and playground.** The guide, the internals notes (a new async-iteration section, ES2018 RegExp notes), the conformance document and the change-from-upstream summary are updated for the 9th edition, and the playground gains an `ES2018` sample category - one runnable sample per feature - run headlessly by the build like the rest.

2017.0.0 (2026.09.03)
---------------------
`   ` `           ` **Build system replaced: Ant is gone, the project now builds with Maven.** The sources moved to the standard Maven layout under a three-module reactor (`buildtools/nasgen`, `core`, `shell`), and the leftover in-JDK make files (`make/*.gmk`, `make/data/symbols`) and jtreg trees (`test/jdk`, `test/hotspot`) — unused since Nashorn was extracted from the JDK — were removed. See README.md for the new commands.

`   ` `           ` **New coordinates: this fork publishes as `org.monflabs.nashorn:nashorn-core`, starting at version 2017.0.0 - the ECMAScript edition it implements, with room to patch -, and calls itself `OpenJDK-Monflabs`.** Upstream released up to `org.openjdk.nashorn:nashorn-core:15.7`; the two can sit side by side anywhere, because the Java packages and the module name are renamed too - see below.

`   ` `           ` Apart from the coordinates, the published artifact is unchanged: the jar no longer carries the legacy `META-INF/INDEX.LIST` or the unused `version.properties.template` and now carries the standard `META-INF/maven` descriptor, but the module descriptor, service registrations and manifest attributes are the same. `nashorn-core` now also has a parent POM (`org.monflabs.nashorn:nashorn-parent`), which is published alongside it.

`   ` `           ` Note for anyone tracking upstream: merges from `openjdk/nashorn` no longer apply to build files.

`   ` `           ` **Java 25 is now the baseline.** The artifacts are compiled with `--release 25`, and a JDK 25 or newer is required to build (maven-enforcer-plugin checks it) as well as to run. Consequences of the move:

* ASM was upgraded from 7.3.1 to 9.10.1, and then removed entirely - see below.
* `ListAdapter` gained a `reversed()` implementation, returning a `ListAdapter.Reversed` view. `List` and `Deque` both declare `reversed()` (from `SequencedCollection`, Java 21) with unrelated return types, so a class implementing both has to declare an override of its own.
* The `jjs` shell no longer consults `System.getSecurityManager()`. Both remaining calls were dead guards - JEP 486 permanently disabled the Security Manager - and the method is now deprecated for removal.
* Two script tests that pin Dynalink's handling of caller-sensitive methods were retargeted: `AccessController.doPrivileged()` and `Thread.getContextClassLoader()` stopped being caller sensitive under JEP 486, so `Class.forName()` and `AccessibleObject.setAccessible()` stand in for them.

`   ` `           ` **ASM is gone; bytecode is generated with the JDK's own `java.lang.classfile` API (JEP 484).** `nashorn-core` now has *no dependencies at all* - the four `org.ow2.asm` artifacts are no longer needed on the module path, and the module descriptor no longer requires them. Nothing about the generated code changes; the engine passes the full suite in both typing modes and all 11552 ECMA-262 tests.

* Compiling JavaScript to bytecode is roughly 5-10% slower than with ASM (measured on Octane's pdfjs.js, 1.4 MB); steady state throughput is unchanged, since the bytecode is the same. The class file writer itself is not the difference - Nashorn has to record each method's instructions and replay them when the class is written, because `java.lang.classfile` only exposes a `CodeBuilder` inside the callback that builds one method, while Nashorn's code generator keeps several methods open at once.
* `--print-code` is reimplemented on the new API. The listing format changed, and the Graphviz graphs written by `--print-code=dir:<dir>` are now plain block-and-edge graphs rather than the annotated ones the old ASM `Textifier` subclass produced.
* `--verify-code` now reports through `ClassFile::verify` rather than ASM's `CheckClassAdapter`.

`   ` `           ` **ECMAScript 2015 is now the only language mode; `--language=es5` is gone.** Everything that used to require `--language=es6` — `let`/`const` and block scoping, arrow functions, `for..of`, template literals, `Symbol`, `Map`/`Set`/`WeakMap`/`WeakSet`, computed properties, shorthand methods, default parameters, binary and octal literals — is simply the language now. `--language` is still accepted so that command lines and embeddings which correctly opted in keep working; `es6` is the only value, and `es5` reports that the mode was removed rather than being silently ignored. Behaviour that changes even for code that never asked for ES6:

* A function declaration inside a block is legal and scoped to that block, so it is no longer visible after the block ends. `--function-statement-error` and `--function-statement-warning` policed a restriction ES2015 removed and have been deleted (both were undocumented). A function declaration in statement position without a block, `if (x) function f(){}`, is still a `SyntaxError`.
* Duplicate properties in an object literal are allowed, in strict mode too, and the last one wins. Two `__proto__` keys remain an error.
* A reserved word cannot be spelled with unicode escapes: `\u0069f` is a `SyntaxError` rather than an identifier, and `var bre\u0061k = 3` no longer declares a variable.
* `Object.seal`, `freeze` and `preventExtensions` return a non-object argument untouched instead of throwing; `isSealed` and `isFrozen` report `true` for one and `isExtensible` reports `false`. `Object.getOwnPropertyNames` coerces a primitive rather than rejecting it.
* `Symbol`, `Map`, `Set`, `WeakMap`, `WeakSet`, `Object.getOwnPropertySymbols` and `Array.prototype.{keys,values,entries}` are always present on the global object.

`   ` `           ` **The `-scripting` exec extension has been removed: backquote is a template literal, and `$EXEC` is gone.** ECMAScript 2015 gives the backquote character to template literals, so `` `ls -l` `` now produces the string `ls -l` instead of running a shell command — including under `-scripting`, where it used to execute.

* The `$EXEC` function, its `$OUT`/`$ERR`/`$EXIT` result globals and the `CommandExecutor` that backed them are deleted along with it.
* Scripts that shell out need `java.lang.ProcessBuilder` through `Java.type`.
* The rest of scripting mode — heredocs, `#` comments, `$ARG`, `$ENV`, `$OPTIONS`, `readLine`, `readFully` — is unaffected.

`   ` `           ` Parsing `for (let x of xs) ...` through the `api.tree` parser used to return the loop variable's declaration and silently drop the loop itself; it now returns the block that scopes the variable, containing both. The tree API's own test suite no longer skips ES2015 scripts, which is how this surfaced.


`   ` `           ` **The rest of ECMAScript 2015 is implemented.** Everything upstream left throwing "is not yet implemented" from the lowering phase now runs, and the engine is measured against the ES2015 slice of a pinned `tc39/test262` commit rather than the frozen ES5.1 branch: 19221 failing executions at the start of the work, 6324 now, compared against a checked-in expectations file that fails on an unexpected pass as well as an unexpected failure.

* **Classes**, including `extends`, `super`, static and computed members, accessors, and `new.target`. A derived constructor's `this` does not exist until `super()` returns, so reading it early, calling `super()` twice, and never calling it at all are each a `ReferenceError`. A class constructor called without `new` is a `TypeError`.
* **Generators**, on virtual threads, so a generator body is an ordinary compiled function: arbitrary control flow, `try`/`finally`, labelled breaks and deoptimisation all work with no special handling, and `return()`/`throw()` run the body's `finally` blocks.
* **Destructuring** in every position, **rest parameters** and **spread**, including a destructuring assignment used for its value and a pattern with a default in a parameter list.
* **Modules**: a module's top level declarations belong to the module rather than the global object, an import is a live binding into the exporting module rather than a copy, and a realm loads each module once. Specifiers resolve as files relative to the module that wrote them.
* **Proxy** and **Reflect**, `Proxy.revocable`, and the `getPrototypeOf`/`setPrototypeOf` traps. A proxy sitting in an ordinary object's prototype chain is not yet consulted.
* **Promise**, with a job queue drained when the JavaScript stack empties.
* **The well-known symbols**: `@@hasInstance`, `@@toPrimitive`, `@@toStringTag`, `@@isConcatSpreadable`, `@@iterator`, `@@species`, `@@unscopables`, and `@@match`/`@@replace`/`@@search`/`@@split`, which `String.prototype.match` and its three siblings now dispatch through. The paths that would have to consult a symbol on every call check a flag first, so a program that installs none pays nothing.
* **`%TypedArray%`**, the intrinsic the nine typed array constructors share. They had none: no `forEach`, `map`, `filter`, `reduce`, `sort`, `join`, `find`, `entries`, `from` or `of`, and the accessors describing a view were properties of every instance rather than of a shared prototype.
* **`RegExp.prototype`'s four symbol methods and `flags`** are the specification's own algorithms over any object, so a subclass that overrides `exec` or a flag is honoured. `u` and `y` are accepted and sticky matching works; code point semantics in `u` mode are not implemented.
* Function names follow ES2015: `var f = function () {}` is called `f`, an accessor is called `get x`, a bound function `bound f`, and a method with a computed key is named after the key once it has been evaluated.

`   ` `           ` Three ES2015 features that upstream reported as working did not.

* An **arrow function never captured `this`** - it saw the global object, in methods, in classes and in strict code alike.
* A **computed property key** was evaluated with every local variable it read typed as undefined, so `function f(){ var k = 'a'; return {[k]: 1} }` returned an object whose only key was the string `"undefined"`.
* A **default or destructured parameter in a nested function** failed an assertion the moment that function was compiled on its own.

`   ` `           ` Two documented exclusions remain: proper tail calls, and Annex B. Async functions and trailing commas in parameter lists are ECMAScript 2017 and are outside the current target rather than removed.

`   ` `           ` **ECMAScript 2017 is complete: every test of the ES2017 slice of `tc39/test262` passes.** The expectations file the run is compared against is empty, so any failure at all fails the build. The last of it was a dozen small conformance items rather than features: a `with` block resolves a compound assignment's name once rather than twice, so `@@unscopables` and a proxy binding object see what 8.1.1.2 says they see; a strict assignment to a name nothing declared is refused where the value is written rather than where the name is looked up, so a right hand side that declares it in the meantime does not save it; a `finally` block that ends abruptly decides what the try statement was worth; two evaluations of the same string are two template sites; destructuring resolves the target it is about to write before it reads the property; a `/ui` pattern folds by CaseFolding.txt rather than by case mapping, so 1FD3 matches 0390; a repetition that matched nothing does not keep what it captured; and writing to an index an array does not have consults its prototype chain, where an accessor is entitled to the write.

`   ` `           ` Four exclusions remain, all outside ECMA-262 8th edition proper: Annex B, proper tail calls, ECMA-402 (`intl402`) and the non-normative `staging` directory.

`   ` `           ` **ECMAScript Annex B is implemented, behind `--annexB`, which is on by default.** Annex B is the normative-optional annex of features the web depends on, and half of it had been in this engine for years without being named: `escape`, `unescape`, `String.prototype.substr`, `Date.prototype.getYear`, `RegExp.prototype.compile` and `__proto__` were all present, and 336 of the annex's 1,086 test262 files already passed. A host could neither ask for that half nor be rid of it. Now the whole of it is here and all of it answers to one switch.

* **New**: the thirteen markup helpers on `String.prototype` (`anchor`, `big`, `blink`, `bold`, `fixed`, `fontcolor`, `fontsize`, `italics`, `link`, `small`, `strike`, `sub`, `sup`); `__defineGetter__`, `__defineSetter__`, `__lookupGetter__` and `__lookupSetter__` in Java rather than only in the opt-in Mozilla shim; HTML-like comments, so `<!--` opens one anywhere and `-->` at the head of a line does too, but not in a module; the legacy pattern grammar, so `\07` is an octal escape, `[--\d]` is a union rather than a broken range, and a lookahead may be quantified; a function declaration under a label and as a clause of an `if`; a call expression as an assignment target, which fails with a runtime `ReferenceError` after the call has been made rather than an early `SyntaxError`; and B.3.3, which gives a function declared in a block a binding in the variable environment as well - the largest part by far, and the one that changes how ordinary sloppy code is scoped.
* **Corrected on the way**: `toGMTString` is now the same function object as `toUTCString` rather than a second one with the same body; `compile` takes a regexp's source and flags from the object rather than reading its properties, refuses a second set of flags, and resets `lastIndex` where the specification says; `substr` requires its receiver to be coercible; `setYear` reads the date before it coerces its argument; the `__proto__` accessors are named `get __proto__` and `set __proto__` and the getter goes through `[[GetPrototypeOf]]`, so a proxy trap runs; and a block-level declaration named `arguments` no longer suppresses the arguments object, which was wrong before Annex B was in the picture.
* **`--annexB=false`** gives an engine with none of it - the built-ins gone from the globals and prototypes, the syntax refused, and a function declared in a block staying in the block. `annexB-on.js`, `annexB-off.js` and `AnnexBTest` hold both halves to it, the last building two engines that disagree in one process. One part is not gated: a `var` may take a simple catch parameter's name either way, because what allows it is also what makes an ordinary catch parameter visible.
* Two things filed under Annex B by the suite are **not** Annex B and were left alone: `RegExp.$1` and the other legacy statics, which are a Stage 3 proposal of their own, and `[[IsHTMLDDA]]`, which only a web host can produce.

`   ` `           ` Eight test262 executions fail, all of one shape - an indirect eval whose block-level function declaration has to update a `var` the global already had - and are named in the expectations file with the reason. `doc/CONFORMANCE.md` says what the annex covers on either side of the flag, and what it costs: seventeen more properties on two prototypes, which every global pays for, measured at 6.6% of the time it takes to build one.

`   ` `           ` An element defined through a property descriptor with all three attributes true now lands in the array's element storage rather than in its property map. The map-held element answered script reads and looked right, but was invisible to the bulk reads that consult the array data alone - `Java.to` on the result of `Array.prototype.slice.call(arguments)` produced an array of undefineds, because the spec-conformant species path fills such a result with CreateDataPropertyOrThrow. Ordinary objects and descriptors with restricted attributes keep the map route; the bug was found by running the new documentation's own samples.


`   ` `           ` **The current realm is now a `ScopedValue` (JEP 506, final in Java 25) rather than a `ThreadLocal`.** `Context.setGlobal` is gone; the realm is established for the duration of an operation with `Context.callWithGlobal`/`runWithGlobal`, so a binding structurally cannot outlive its scope or leak to the next task on a pooled thread, and reads are cheaper on the virtual threads that generator and async bodies run on.

* A `Java.extend` adapter method called from a foreign thread gets its realm differently now: the generated method checks whether the adapter's realm is already current - every call from script - and falls through directly if so, otherwise handing the boxed call to a bridge that runs inside a scoped binding.
* The imperative save/set/restore machinery, including the restorer `Runnable` the old adapters threaded through every call, is gone with it.
* Anyone using the internal `Context` API directly must wrap their evaluation in `callWithGlobal` instead of pairing `setGlobal` calls.

`   ` `           ` **The Java packages and the module are renamed: `org.openjdk.nashorn.*` is now `org.monflabs.nashorn.*`, and the module `org.openjdk.nashorn` is now `org.monflabs.nashorn`** (the shell module likewise, `org.monflabs.nashorn.shell`). With the Maven coordinates, the packages and the module name all carrying this fork's own name, an upstream `org.openjdk.nashorn:nashorn-core` jar and this artifact can coexist on a class path *and* on a module path - there is no split package and no module name clash.

The cost is source compatibility: embedders coming from upstream must adjust their imports and any `--add-exports`/`--add-opens` flags, though code that only uses `javax.script` needs no change at all. The engine's registered names are dealt with the same way - see the next entry.

`   ` `           ` **The script engine registers as `nashorn-monflabs` instead of `nashorn`.** The rename exists for the same reason as the package rename: the plain name belongs to the official Nashorn library, and when both artifacts are on one class path a `getEngineByName("nashorn")` lookup should keep meaning the official one. `ScriptEngineManager.getEngineByName("nashorn-monflabs")` (or `"Nashorn-Monflabs"`) finds this engine unambiguously; the generic aliases `js`, `JavaScript` and `ECMAScript`, the MIME types and the `js` extension are unchanged, as they were never Nashorn's own name. Embedders that instantiate `NashornScriptEngineFactory` directly are unaffected.

`   ` `           ` **A debugger, speaking the Chrome DevTools Protocol.** `--inspect` (and `--inspect-brk`, which waits for the client and pauses at the first statement) makes an engine listen the way `node --inspect` does - `Debugger listening on ws://127.0.0.1:9229/…` - so Chrome DevTools, VS Code and any other client that attaches to Node attaches to Nashorn. The options work on the `jjs`/`Shell` command line and as engine arguments alike.

What a client gets:

* Breakpoints, stepping, and call frames with local, closure, block, catch, with and global scopes.
* `this`, evaluation in a frame, a `console` object whose calls reach the client, and pausing on exceptions.
* A pause at the top level of a script opens on a *Script* scope holding what scripts declared, with the whole global object folded beneath it.
* Java objects - arrays, lists, maps, beans, `Java.type` classes - expand to their elements, entries and properties, and a `debugger;` statement pauses when a client is attached.

How it is put together:

* The protocol server lives in a new published artifact, `org.monflabs.nashorn:nashorn-debugger` (module `org.monflabs.nashorn.debugger`), written without third-party dependencies. `nashorn-core` finds it through a `DebuggerFrontend` service and fails clearly when it is absent.
* Under `--debugger`, which `--inspect` implies, the code generator emits statement and function entry/exit hooks and every variable lives in a scope object. Without it nothing is compiled differently and nothing runs slower.
* A public, protocol-neutral API, `org.monflabs.nashorn.api.debugger`, sits between the two.

Known limits: a generator or async body pauses on its own thread and shows its own frames only; "uncaught" is decided when the exception leaves the outermost script frame; one client at a time.

`   ` `           ` **A paused script can be terminated.** `PausedEvent.terminate()` ends the script on the spot: the pause returns by throwing `ScriptTerminated`, an `Error` outside the reach of a script `catch`, and the debugger keeps re-throwing at every statement hook until the script's frames have unwound, so not even `while (true) { try { … } catch (e) {} }` survives it. Loops also gained a hook on their back edge, so an empty body - `while (true) {}` - pauses like any other. Over the protocol this is `Runtime.terminateExecution`, honoured immediately when paused and armed for the next pause when not.

`   ` `           ` **A playground.** A new unpublished reactor module, `playground/`, builds an executable jar (`java -jar playground/target/nashorn-playground-2017.0.0-all.jar`): a Swing application with a library of samples - getting started, the ES2015/ES2016/ES2017 feature sets with an Annex B pair, and the Nashorn extensions - an editor, a console, a statement-by-statement echo mode, a Stop that ends runaway scripts through the debugger, and a *Debug in Chrome* toggle that serves the Chrome DevTools Protocol. Every bundled sample is run by the build, so the library cannot drift from the engine. Writing the samples found three real bugs, fixed here: a regular expression literal inside a template substitution failed to parse (`` `${s.replace(/x/g, '')}` `` was "Expected an operand but found /"), because the lexer scans a substitution to its closing brace in one pass and left the slash for a parser that never saw it; the var-scoped binding B.3.5 gives a catch parameter's name tripped a code-generation assertion when the program also had an eval (or ran under `--debugger`) and a block-level function declaration, because no name ever resolves to that binding and only uses marked symbols as scope-worthy; and converting to a primitive a `JSObject` whose `getDefaultValue` is the `AbstractJSObject` default produced `TypeError: cannot.get.default.string` - the message key, unresolved - instead of the message.

`   ` `           ` **Script libraries.** A `ScriptLibrary` (`org.monflabs.nashorn.api.scripting`) names a set of Java values to define as globals and scripts to evaluate at the top level, and the engine installs it into *every* global it creates - the default context's, each `createBindings()`, a `loadWithNewGlobal`, the shell's - before any script runs there. A library reaches the engine only by being handed to the builder's `library(...)` (or a deprecated `NashornScriptEngineFactory.getScriptEngine` overload) - there is no discovery and no option, so a bare engine has none; one library replaces an earlier one of the same name, and a library that fails fails the engine with a message naming it. A guide page, *Script libraries*, walks through building one.

`   ` `           ` The public parser API (`org.monflabs.nashorn.api.tree`) can now represent the syntax the two editions after ES2015 added: `**` is `Tree.Kind.EXPONENT`, `**=` is `EXPONENT_ASSIGNMENT`, and `await` is a `UnaryTree` of kind `AWAIT`. `Parser.parse` used to fail an assertion on any of them - found by running the playground's samples through it.

`   ` `           ` The playground's console now sits beside the script rather than beneath it, with the README under both, and in the echo mode it mirrors the script line by line: before each statement runs the console pads to that statement's line, so what it prints and the `// value` it evaluates to land next to it - as far as possible, since output that has already run past a line stays where it is. The statement splitter behind the mode also learned that the parser hoists a for-in/of head's `var` into the program's own list, out of order and inside the loop - `for (var v of values)` used to be cut at `for (`. Every sample now runs in the echo mode as well as plainly, so the build catches that class of bug.

`   ` `           ` A script library can reach into the global: `ScriptLibrary.initialize(JSObject global)` is called in each new global once the library's globals are defined and its scripts have run, with the global object itself as a mirror bound to its realm, for what is easier done from Java than declared - a method on a built-in prototype, a function the scripts declared and Java wants to wrap. Libraries go one after the other, so an initializer sees the ones before it complete. The guide shows the same `capitalize` method added to `String.prototype` both ways, from a library script and from Java.

`   ` `           ` `ScriptUtils.convert(null, type)` follows the language for a primitive target - 0 for the numeric primitives, `false` for `boolean`, as ToNumber(null) and ToBoolean(null) say - where it returned `null`, which a caller converting to a primitive could do nothing with. A reference target still gets `null`. The script-libraries guide's Java `area` function is written with it, so that `area("2")`, `area()` and `area(null)` answer the way a script function would rather than with a `ClassCastException`.

`   ` `           ` **`ScriptUtils` has the language's abstract operations, for Java code a script calls.** A `JSObject` function among a script library's globals receives what a script passes - primitives, `null`, `undefined`, mirrors - and these are the tests and conversions the language applies to such values, named after the specification and delegating to the engine's implementation: `typeOf`, `isUndefined`, `isNullOrUndefined`, `isString`, `isNumber`, `isPrimitive`, `isCallable` and `undefined()`; `toNumber`, `toInt32`, `toUint32`, `toUint16`, `toLong`, `toBoolean`, `toString`, `toPrimitive` with and without a hint, and `toObject`; `strictEquals`, `looseEquals` (which applies ToPrimitive to a mirror, as the runtime does to its own objects), `sameValue` and `sameValueZero`; and `requireObjectCoercible`, `typeError(message)` and `rangeError(message)`, script errors for Java to throw. A mirror converts through its own realm; making a script error or a wrapper object needs the caller's realm, and the helpers say so when there is none rather than failing deep inside. The script-libraries guide's `area` uses them.

`   ` `           ` **An event loop.** The realm's job queue now runs macrotasks behind the microtasks - timers, tasks posted from other threads, and a count of operations in flight - drained when the outermost script call unwinds until the script is idle. So `eval` returns when a script's timers have fired and its requests have completed, not merely when its synchronous code is done, and a script that scheduled nothing returns exactly as before.

* A public `EventLoop` API (`org.monflabs.nashorn.api.scripting`) gives Java code the pieces: `queueMicrotask`, `schedule` with a cancellable `Timer`, `pending()` completing from any thread, and `post`. Tasks run on the script's thread, realm bound.
* Interrupting the thread ends a loop that never goes idle.
* `ScriptUtils.error(message)` joins `typeError` and `rangeError`.

`   ` `           ` **The standard libraries.** `nashorn-core` now holds what a script expects from its host beyond the language, as `ScriptLibrary` classes in the engine that an embedder hands to the builder's `library(...)` - not installed automatically: the `host` library - WHATWG `setTimeout`, `clearTimeout`, `setInterval`, `clearInterval` on the event loop, `queueMicrotask` on the microtask queue, and forgiving `atob`/`btoa` - and the `fetch` library - `fetch`, `Headers`, `Request` and `Response` over the JDK's `HttpClient`, the promise settling on the script's thread, an HTTP error resolving with `ok` false and a network failure rejecting with a `TypeError`. Hand each to the builder to have it. The host functions are built-in `ScriptFunction`s over one Java switch; `Headers`, `Request` and `Response` are `@ScriptClass` built-ins - real prototypes, read-only accessors, `Symbol.iterator`, exactly the shape WebIDL gives them - installed into a global on request by `Global.installFetchLibrary`; a *Standard Libraries* section documents them, and the playground runs a sample per feature, its `fetch` against public APIs - Open-Meteo's weather and GitHub's.

`   ` `           ` Three things Java code that gives scripts objects needed and could not have: `new Promise(executor)` accepts any callable - a `JSObject` function implemented in Java - where it insisted on a script function, though 25.4.3.1 asks IsCallable; `Object.keys` answers for a `JSObject` implemented in Java with its `keySet()`, where it returned nothing; and the exception `ScriptUtils.typeError`, `rangeError` and `error` make has its error object ready for `getEcmaError()` at once, so Java can reject a promise with it, where the object was only filled in for an exception that had crossed out of a script.

`   ` `           ` **`NashornScriptEngineBuilder`.** An engine is built one choice at a time - `annexB`, `strict`, `scripting`, `dumpStackOnError`, `debugger`, `inspect`, or any option in its command-line spelling through `option(...)`; `classLoader`, `classFilter`, `library` - and `build()` validates the options as the command line would. A builder starts with no options and can be reused. The `getScriptEngine` overloads of `NashornScriptEngineFactory` that took options, a class loader, a class filter or libraries in their eight combinations are deprecated and kept; the no-argument `getScriptEngine()` remains the `javax.script` entry point.

`   ` `           ` The builder names the rest of the engine's configuration: `java(false)` (`--no-java`, the bluntest sandbox), `syntaxExtensions`, `typedArrays`, `optimisticTypes`, `lazyCompilation`, `classCacheSize`, `persistentCodeCache`, `globalPerEngine`, `timeZone(TimeZone)`, `locale(Locale)`, `classPath`, and `modulePath(path, modules...)`, which insists on the modules to resolve. The diagnostic switches stay with `option(...)`.

`   ` `           ` `--no-typed-arrays` now removes the typed-array properties from the global, as `--no-java` removes Java's: they used to remain as properties holding `null`, so `typeof Uint8Array` said "object" on an engine configured not to have it.

`   ` `           ` **Modules have a public door: pluggable loaders, consumed with `import`.** A source handed to `eval` - or a file handed to `jjs` - that parses as a module runs as one, the completion value being the module's namespace. (`import` and `export` are reserved words, so a module is never a valid script; the engine re-parses on that failure.)

Where a specifier comes from is the engine's module-loading chain (`org.monflabs.nashorn.api.modules`, registered with the builder's `moduleLoader`): every loader is asked in order and the first that answers wins, null meaning "not mine". Three loaders ship:

* `PathModuleLoader` - files under a root, `./` against the importer, absolute as itself.
* `ResourceModuleLoader` - class-path resources under an optional root, named `classpath:/...`.
* `JavaModuleLoader` - modules whose exports are Java values, `default` included; fixed values, a namespace per realm.

`ModuleLoader` is one method to implement for any other source of modules. No loader registered keeps today's filesystem resolution; a specifier nobody answers is a link-time `TypeError` naming it and its importer.

`   ` `           ` **Trace listeners: the debugger streams statements and completion values without pausing.** `Debugger.addTraceListener` registers a passive observer beside the pausing kind: `statementReached(script, line, column, depth)` for every statement hook, and `completionValue(script, line, value)` for every program-level expression statement - what `eval` would return if the program ended there, the `:return` store the lowering pass makes anyway, now surfaced by a fourth hook the code generator emits under `--debugger` beside statement, enter and exit. Callbacks run on the script's own thread with further hooks suppressed, so a listener can read the value through `DebugValues` - `description`, `evaluateWith(context, "JSON.stringify(this)", value)` - without re-triggering itself; without a listener the stream costs the same single static read as every other hook, and without `--debugger` nothing is emitted at all.

`   ` `           ` The playground's *Log expression values* is instrumentation now, not source rewriting: the runner registers a trace listener and evaluates the untouched program once, where it used to cut the script into statements, eval them one by one and wrap `print`/`console.log` in a helper script that parsed `Error` stacks for the caller's line. Alignment comes from the statement stream - inside a loop the body's line is announced per iteration - and values from the completion stream, so `let`/`const` now carry across statements like the one program they always were, and debugging with the mode on stops being weird: DevTools sees one script with real line numbers and working breakpoints instead of a script per statement plus a helper.

`   ` `           ` **A Swing debugger, in-process.** A new unpublished reactor module, `debugger-ui` (`org.monflabs.js.debugger.ui`), is a Chrome DevTools Protocol *client* rather than the server the `debugger` module already had. `DebuggerPanel` is an embeddable Swing component laid out like DevTools' Sources panel - a script navigator, a source view with a breakpoint gutter and an execution pointer, a sidebar of call stack, watch expressions, scopes and breakpoints, and a console that evaluates against the selected frame - and it attaches to any engine running with `--inspect` over a WebSocket.

* It talks only the wire protocol. Its `cdp` transport is asynchronous, one `CompletableFuture` per request, built on the JDK's `java.net.http.WebSocket`, so its only compile dependency is RSyntaxTextArea for the editor.
* The model logic is a headless `DebugSession`, tested against a real engine and server: scripts, breakpoints re-armed on every attach because the server forgets them on disconnect, the pause epoch that drops object ids gone stale on resume, and a detach that resumes a paused script first.
* Breakpoints are keyed by url, never by script id, and the panel keeps one session for its life, so they survive detach and reattach.
* One client attaches at a time; a second is refused with a clear message.

A guide section, *The Swing debugger*, shows the embedding.

`   ` `           ` **The playground debugs in-app.** A **Debug here** button opens the built-in `DebuggerPanel` on the playground's own engine and runs the sample paused at its first statement: it starts the debugger server if it is off, opens (or reuses) one debugger window, and arms the pause only once the client has connected, so the first stop always has something to show. Closing the window detaches but leaves the server up; the built-in debugger and an attached Chrome are mutually exclusive, and the button says so when Chrome holds the one client slot. To make a breakpoint set once keep hitting on every run, `ScriptRunner` now gives each evaluated file a stable url with an appended `//# sourceURL` directive - the engine otherwise mints a fresh `nashorn://script/<id>/...` per `eval`, so a by-url breakpoint would never re-resolve; appended, the directive fixes the url without shifting any real line number.

`   ` `           ` `print` now reaches an attached debugger's console. It is Nashorn's console primitive, but it wrote only to the output stream, so a Chrome DevTools Protocol client - the built-in Swing debugger, or Chrome itself - never saw it, only `console.log` and its kin. It now notifies the debugger the same way `console.log` does, in addition to writing to the stream, so a client's console shows it while stdout is unchanged; the notification is skipped when no debugger is attached.

`   ` `           ` **A Node module resolver, starting with `fs`.** The engine now ships a built-in resolver for Node's own modules, reached the way Node reaches them - `import fs from "fs"`, or `"node:fs"` - and consulted before an embedder's own module loaders and the filesystem, so a bare `fs` always means the built-in.

The one module so far is `fs`, a Java implementation over `java.nio.file` in all three Node shapes: synchronous (`readFileSync`), an error-first callback (`readFile`), and `fs.promises`. The async forms run the I/O on a background thread and settle on the realm's event loop, so `eval` waits for them and `async`/`await` reads naturally. It covers:

* Files: `readFile`/`writeFile`/`appendFile`/`truncate`/`copyFile`/`rename`/`unlink`.
* Directories: `readdir` with `Dirent`, `mkdir`, `rmdir`, `rm` recursive, `mkdtemp`.
* Metadata: `stat`/`lstat` with a `Stats` object, `realpath`, `access`, `chmod`.
* Links: `symlink`/`readlink`, plus `existsSync` and `fs.constants`.

Node error codes (`ENOENT`, `EEXIST`, ...) are reported. Files are text - `readFile` returns a string, UTF-8 by default or the encoding given (`latin1` for a byte-preserving round trip) - since the engine has no Node `Buffer`. A guide page, *Node compatibility*, and a playground sample show it.

`   ` `           ` The Node resolver also answers `import { Buffer } from "buffer"` with a `Buffer` class - a `Uint8Array` subclass with Node's encodings (`hex`, `base64`, `utf8`, `latin1`, `utf16le`) and the `readUInt*`/`writeUInt*`/`Float`/`Double` accessors, implemented in Java (each buffer is a real `Uint8Array` reparented onto a `Buffer.prototype`); a binary `fs` read (no encoding) returns a `Uint8Array`, which `Buffer.from` upgrades.

`   ` `           ` The Node resolver adds `import os from "os"` - system information over the JVM's own facilities, all synchronous as in Node: `platform`/`arch`/`type`/`release`/`version`/`machine`, `hostname`/`homedir`/`tmpdir`/`EOL`/`devNull`, `cpus`/`availableParallelism`/`totalmem`/`freemem`/`endianness`, `uptime`/`loadavg`/`userInfo`/`networkInterfaces`, and `os.constants`. A few values approximate a real OS (uptime is the JVM's, cpus reports the count with best-effort detail).
