package org.origamicircuit.recex;

import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/* RecEx - Recursive Expression Pattern Syntax Reference
 *
 * =================================== Compiling a Pattern ===================================
  *
  * A pattern can be compiled using RecEx.compile() or by directly creating a new RecEx.Pattern.
  * The compile methods are shorthand for the corresponding Pattern constructors.
  *
  * RecEx.Pattern pattern = RecEx.compile(expression);
  * RecEx.Pattern pattern = RecEx.compile(expression, flags);
  *
  * RecEx.Pattern pattern = new RecEx.Pattern(expression);
  * RecEx.Pattern pattern = new RecEx.Pattern(expression, flags);
  *
 * ==================================== Supplying Functions ==================================
  *
  * Custom functions (hooks) are registered on a compiled Pattern instance using putFunc():
  *
  * pattern.putFunc(0, context -> ...);
  * pattern.putFunc("myFunc", context -> ...);
  *
  * Both numeric indices (referenced as %0;, %1;) and string names (referenced as %<myFunc>;)
  * are supported. Functions are validated and frozen on the first match execution; calling
  * putFunc() afterward throws a RecExPatternFrozenException.
  *
 * ====================================== Default Flags ======================================
  *
  * The default flags are C and U. All other flags are disabled.
  *
  * Uppercase flag letters enable a flag, while lowercase letters disable it.
  * Flags can be combined, and groups can override inherited flags locally.
  *
  * Flag Letters
  * 
  * I / i	case-insensitive matching.
  * M / m	multiline mode, allowing ^ and $ to match line boundaries.
  * S / s	dot-all mode, allowing . to match line terminators.
  * U / u	Unicode-aware character classes and whitespace handling.
  * X / x	free-spacing mode and comments.
  * C / c	automatic capturing of ordinary groups.
  * L / l	makes quantifiers lazy by default.
  * R / r	automatically calls a subroutine immediately after its definition.
  *
  *
 * ================================ Literals and Simple Atoms ================================
  *
  * Ordinary characters match themselves.
  * The dot (.) matches any character except a line terminator by default. With S enabled,
  * it also matches line terminators.
  * The caret (^) matches the beginning of the input, or a line beginning when M is enabled.
  * The dollar sign ($) matches the end of the input, or a line ending when M is enabled.
  * The vertical bar (|) separates alternatives.
  * Parentheses define groups, and square brackets define character classes.
  *
 * ==================================== Character Classes ====================================
  *
  * Square brackets define a character class and match one character from the specified set.
  * A leading caret negates the class.
  *
  * [abc] matches a, b, or c.
  * [a-z] matches characters from a through z.
  * [^abc] matches any character except a, b, or c.
  *
  * A hyphen defines a range between two literal characters. The range must be ascending
  * and cannot have identical endpoints. A hyphen at the beginning or end of a character
  * class is not treated as a literal hyphen and must be escaped.
  *
  * [\-abc] includes a literal hyphen.
  * [abc\-] includes a literal hyphen.
  *
  * Character classes can contain supported escape sequences. Range endpoints must be
  * literal characters.
  *
 * ===================================== Escape Sequences ====================================
  *
  * \d matches a digit.
  * \D matches a non-digit.
  * \w matches a word character.
  * \W matches a non-word character.
  * \s matches whitespace.
  * \S matches non-whitespace.
  * \v matches vertical whitespace.
  * \V matches non-vertical whitespace.
  * \h matches horizontal whitespace.
  * \H matches non-horizontal whitespace.
  *
  * \n matches a line feed.
  * \r matches a carriage return.
  * \t matches a tab.
  * \f matches a form feed.
  * \0 matches a null character.
  * \\ matches a literal backslash.
  *
  * \b matches a word boundary.
  * \B matches a non-word boundary.
  *
  * \a matches a non-strict absolute start.
  * \A matches a strict absolute start.
  * \z matches a non-strict absolute end.
  * \Z matches a strict absolute end.
  *
  * The uppercase A and Z forms are strict and require the actual beginning or end of
  * the input. The lowercase a and z forms also permit vertical whitespace between the
  * current position and the corresponding absolute boundary.
  *
  * The following characters can be escaped to match them literally:
  * [ ] ( ) { } @ & ^ $ | ? + * - ~ .
  *
  * A space and # can also be escaped to match them literally, including when X is enabled.
  *
 * ======================================= Quantifiers =======================================
  *
  * Quantifiers apply to the immediately preceding expression.
  *
  * ? matches zero or one occurrence.
  * * matches zero or more occurrences.
  * + matches one or more occurrences.
  * {...} specifies explicit repetition counts or ranges.
  *
  * Quantifiers are greedy by default. The L flag makes them lazy by default.
  * A quantifier can be followed by + to force greedy matching, ? to force lazy matching,
  * or ~ to make it possessive. Possessive quantifiers are always greedy and prevent
  * backtracking into the quantified expression.
  *
  * Explicit Quantifiers
  *
  * Explicit quantifiers use commas to separate individual repetition counts or ranges.
  * A hyphen separates the endpoints of a range.
  *
  * {3} specifies exactly three repetitions.
  * {1,3,5} specifies one, three, or five repetitions.
  * {2-5} specifies between two and five repetitions, inclusive.
  * {-5} specifies a range with no lower bound and an upper bound of five.
  * {3-} specifies a range with a lower bound of three and no upper bound.
  * {1,3-5,8} specifies one, three through five, or eight repetitions.
  *
  * ⚠ Commas separate individual entries; they do not separate the endpoints of a range. ⚠
  * Empty entries are invalid. Ranges must be defined, ascending, and non-overlapping.
  * A range cannot have identical endpoints.
  *
 * =============================== Zero-Width Quantifier Loops ===============================
  *
  * A repeated expression must make progress through the input whenever it succeeds.
  * If a quantifier attempts another repetition and the expression succeeds without
  * consuming any input, a runtime zero-width quantifier loop exception is thrown.
  *
  * This does not mean that a quantifier cannot match zero repetitions. For example,
  * a* can successfully match an empty string. The exception occurs when an actual
  * repetition succeeds with zero width, leaving the engine unable to advance.
  *
  * This can also happen through an alternation. An expression may have one alternative
  * that consumes input and another that succeeds without consuming anything. If the
  * zero-width alternative is selected during repetition, it can cause the runtime
  * exception. Ensure that successful iterations consume input if the loop is expected
  * to complete normally.
  *
 * ======================================= Alternation =======================================
  *
  * The vertical bar (|) separates alternatives.
  * Alternatives are attempted from left to right.
  *
 * ========================================== Groups =========================================
  *
  * Ordinary parentheses define a group. Whether the group captures by default depends
  * on the C flag.
  *
  * Explicit group settings use the following order:
  *
  * (?[@][^][flags][behavior][<name>][:|;]expression)
  *
  * The question mark begins the explicit group-settings form.
  * The optional @ defines the group as a subroutine.
  * The optional ^ creates a new frame.
  * Flags override inherited flags for the group.
  * A behavior operator specifies special group behavior.
  * A name must be enclosed in angle brackets.
  * The colon or semicolon terminates the settings and is required.
  *
  * The colon (:) explicitly makes the group non-capturing.
  * The semicolon (;) explicitly makes the group capturing.
  * Without explicit settings, the C flag determines whether an ordinary group captures.
  *
  * Group names must be enclosed in angle brackets:
  *
  * (?<name>:expression)
  * (?<name>;expression)
  *
  * The @ setting defines a subroutine:
  *
  * (?@<name>:expression)
  *
  * A subroutine can be called using @<name> or its numeric reference.
  * When R is enabled for the definition, the subroutine is automatically called immediately
  * after its definition.
  *
  * The ^ setting creates a new frame:
  *
  * (?^:expression)
  *
  * Frames provide an execution scope that can distinguish captures made during different
  * subroutine or group invocations. Frame-filtered back-references use this information
  * to select captures associated with a particular calling context.
  *
  * Group Behaviors
  *
  * ~ makes the group atomic.
  * >= creates a positive lookahead.
  * >! creates a negative lookahead.
  * <= creates a positive lookbehind.
  * <! creates a negative lookbehind.
  *
 * ======================================== References =======================================
  *
  * There are three reference operators:
  *
  * % calls a function.
  * @ calls a subroutine.
  * & references a captured group.
  *
  * Numeric references use a terminating semicolon:
  *
  * %0; calls function zero.
  * @0; calls subroutine zero.
  * &0; references capture group zero.
  *
  * Named references use angle brackets:
  *
  * @<name> calls a named subroutine.
  * &<name> references a named capture group.
  * %<name> calls a named function.
  *
  * ------------------------------------- Back-References -------------------------------------
  *
  * A back-reference can select a particular capture occurrence using square brackets.
  * The default index is -1, which selects the most recent capture. (this is to simulate regex behavior of only capturing last occurrence)
  *
  * &<name> references the most recent capture.
  * &<name>[0] references the first capture.
  * &<name>[1] references the second capture.
  * &<name>[-1] references the most recent capture.
  *
  * Positive indices count from the beginning of the capture history.
  * Negative indices count backward from the end.
  *
  * ------------------------------ Frame-Filtered Back-References -----------------------------
  *
  * One or more carets can be placed immediately after the & operator to filter captures
  * by frame scope.
  *
  * &^<name>
  * &^^<name>
  * &^0;
  * &^^0;
  *
  * These carets do not create frames. Without carets (&<name>), a back-reference searches
  * across all frames. One caret (&^) filters to the current active frame, two carets (&^^)
  * filter to the parent frame, and additional carets continue upward through the frame
  * ancestry.
  *
  * The optional capture index still applies. The engine searches the capture history
  * from the specified index in the appropriate direction until it finds a capture
  * associated with the selected frame.
  * ⚠ If the required frame or matching capture does not exist, the back-reference fails. ⚠
  * 
 * ================================ Free-Spacing and Comments ================================
  *
  * The X flag enables free-spacing mode.
  * Outside character classes, ordinary spaces, tabs, carriage returns, and line feeds
  * are ignored.
  * The # character begins a comment that continues until the next line feed or the
  * end of the expression.
  * Escaped spaces and escaped # characters remain literal characters.
  *
 * ====================================== Safety Limits ======================================
  *
  * Patterns support execution limits through the Pattern configuration methods.
  *
  * setMaxSteps(long) sets the maximum number of engine steps allowed per match attempt.
  * setTimeout(long) sets the maximum execution time in nanoseconds.
  * setMaxDepth(long) sets the maximum recursion depth.
  *
  * A limit of zero or less disables that limit.
  * Exceeding a configured limit causes the corresponding runtime exception.
*/

/**
 * Provides the primary static entry point for the RecEx engine.
 *
 * <p>This class provides convenience methods for compiling expressions,
 * performing matches and searches, counting matches, extracting text,
 * splitting input, tokenizing input, and replacing matched content.
 *
 * <p>For more control over pattern configuration and repeated operations,
 * expressions can be compiled into Pattern instances.
 * 
 * <p>All exceptions defined by RecEx extend {@link RecExException}, allowing callers
 * to catch library exceptions through a single common type.
 * 
 */
public class RecEx {
	public static void main(String[] args) {
		Pattern pat = RecEx.compile(
			"""
			(?@<name>:[a-zA-Z_:][\\w:\\-.]*~)
			(?@<string>:"[^"<>]*~" | '[^'<>]*~')
			(?@^Rc<node>:
				\\<
				(?<tag>;@<name>)
				(\\s+~ @<name> \\s*~ = \\s*~ @<string>)*~
				\\s*~
				(
					/\\>
					|
					\\>
					(@<node> | [^<>]+~)*~
					\\</&^<tag>\\>
				)
			)
			\\s*~
			""",
			"X"
		);
		boolean test = pat.matches(
			"""
			<page id="home">
					<title>Welcome &amp; Hello</title>
					<body class="main">
							<p>Check if 1 &lt; 2 and 3 &gt; 1.</p>
							<br/>
							<footer note="end">Done!</footer>
					</body>
			</page>
			"""
		);
		System.out.println(test);
	}
	// Static Pattern Creation & Pattern Matching & Searching Shorthands
		// Pattern Compilation
			/**
			 * Compiles an expression into a reusable pattern using the default flags.
			 *
			 * <p>The default flags are {@code C} (automatic capturing) and {@code U}
			 * (Unicode mode). All other flags are disabled.
			 *
			 * @param expression the expression to compile
			 * @return the compiled pattern
			 * @throws RecExPatternCompilerException if the expression contains invalid syntax or references
			 */
			public static Pattern							compile(String expression)																							{return new Pattern(expression, "");}
			/**
			 * Compiles an expression into a reusable pattern using the specified flags.
			 *
			 * <p>Uppercase flag characters enable their corresponding flags, while
			 * lowercase characters disable them. Flags not specified retain their default state.
			 *
			 * @param expression the expression to compile
			 * @param flags the flags to apply during compilation
			 * @return the compiled pattern
			 * @throws RecExPatternCompilerException if the expression contains invalid syntax or references
			 * @throws RecExInvalidFlagException if the flags string contains an unrecognized flag character
			 */
			public static Pattern							compile(String expression, String flags)																			{return new Pattern(expression, flags);}
		// Replacement Compilation
			/**
			 * Compiles a replacement expression into a reusable replacement.
			 *
			 * @param expression the replacement expression to compile
			 * @return the compiled replacement
			 */
			public static Replacement						compileReplacement(String expression)																				{return new Replacement(expression);}
		// Looking At
			/**
			 * Attempts to match an expression at the beginning of the input string, reading forward.
			 *
			 * @param expression the expression to match
			 * @param string the input string to match against
			 * @return {@code true} if the expression matches at the starting position; {@code false} otherwise
			 */
			public static boolean							lookingAt(String expression, String string)																			{return compile(expression).lookingAt(string);}
			/**
			 * Attempts to match an expression at the specified position, reading forward.
			 *
			 * @param expression the expression to match
			 * @param string the input string to match against
			 * @param start the position at which matching begins
			 * @return {@code true} if the expression matches at the specified position; {@code false} otherwise
			 */
			public static boolean							lookingAt(String expression, String string, int start)																{return compile(expression).lookingAt(string, start);}
			/**
			 * Attempts to match an expression at the specified position and in the specified direction.
			 *
			 * @param expression the expression to match
			 * @param string the input string to match against
			 * @param start the position at which matching begins
			 * @param read {@code true} to read forward; {@code false} to read backward
			 * @return {@code true} if the expression matches at the specified position; {@code false} otherwise
			 */
			public static boolean							lookingAt(String expression, String string, int start, boolean read)												{return compile(expression).lookingAt(string, start, read);}
		// Matches
			/**
			 * Tests whether the expression matches the entire input string.
			 *
			 * @param expression the expression to match
			 * @param string the input string to match against
			 * @return {@code true} if the entire input string matches; {@code false} otherwise
			 */
			public static boolean							matches(String expression, String string)																			{return compile(expression).matches(string);}
			/**
			 * Tests whether the entire input string matches the expression in the specified direction.
			 *
			 * @param expression the expression to match
			 * @param string the input string to match against
			 * @param read {@code true} to read forward; {@code false} to read backward
			 * @return {@code true} if the entire input string matches; {@code false} otherwise
			 */
			public static boolean							matches(String expression, String string, boolean read)																{return compile(expression).matches(string, read);}
		// Search
			/**
			 * Searches the input string for the first occurrence of the expression, reading forward.
			 *
			 * @param expression the expression to search for
			 * @param string the input string to search
			 * @return {@code true} if a match is found; {@code false} otherwise
			 */
			public static boolean							search(String expression, String string)																			{return compile(expression).search(string);}
			/**
			 * Searches the input string for the first occurrence of the expression, starting at the specified position.
			 *
			 * @param expression the expression to search for
			 * @param string the input string to search
			 * @param start the position at which searching begins
			 * @return {@code true} if a match is found; {@code false} otherwise
			 */
			public static boolean							search(String expression, String string, int start)																	{return compile(expression).search(string, start);}
			/**
			 * Searches the input string for the first occurrence of the expression, starting at the specified position and reading in the specified direction.
			 *
			 * @param expression the expression to search for
			 * @param string the input string to search
			 * @param start the position at which searching begins
			 * @param read {@code true} to read forward; {@code false} to read backward
			 * @return {@code true} if a match is found; {@code false} otherwise
			 */
			public static boolean							search(String expression, String string, int start, boolean read)													{return compile(expression).search(string, start, read);}
		// Match
			/**
			 * Attempts to match the expression at the beginning of the input string, reading forward.
			 *
			 * @param expression the expression to match
			 * @param string the input string to match against
			 * @return the match result, or {@code null} if no match is found
			 */
			public static MatchResult						match(String expression, String string)																				{return compile(expression).match(string);}
			/**
			 * Attempts to match the expression at the specified position, reading forward.
			 *
			 * @param expression the expression to match
			 * @param string the input string to match against
			 * @param start the position at which matching begins
			 * @return the match result, or {@code null} if no match is found
			 */
			public static MatchResult						match(String expression, String string, int start)																	{return compile(expression).match(string, start);}
			/**
			 * Attempts to match the expression at the specified position and in the specified direction.
			 *
			 * @param expression the expression to match
			 * @param string the input string to match against
			 * @param start the position at which matching begins
			 * @param read {@code true} to read forward; {@code false} to read backward
			 * @return the match result, or {@code null} if no match is found
			 */
			public static MatchResult						match(String expression, String string, int start, boolean read)													{return compile(expression).match(string, start, read);}
		// Full Match
			/**
			 * Attempts to match the expression against the entire input string, reading forward.
			 *
			 * @param expression the expression to match
			 * @param string the input string to match against
			 * @return the match result, or {@code null} if the entire input string does not match
			 */
			public static MatchResult						fullMatch(String expression, String string)																			{return compile(expression).fullMatch(string);}
			/**
			 * Attempts to match the expression against the entire input string in the specified direction.
			 *
			 * @param expression the expression to match
			 * @param string the input string to match against
			 * @param read {@code true} to read forward; {@code false} to read backward
			 * @return the match result, or {@code null} if the entire input string does not match
			 */
			public static MatchResult						fullMatch(String expression, String string, boolean read)															{return compile(expression).fullMatch(string, read);}
		// Find
			/**
			 * Finds the first occurrence of the expression in the input string, reading forward.
			 *
			 * @param expression the expression to find
			 * @param string the input string to search
			 * @return the match result, or {@code null} if no match is found
			 */
			public static MatchResult						find(String expression, String string)																				{return compile(expression).find(string);}
			/**
			 * Finds the first occurrence of the expression, starting at the specified position.
			 *
			 * @param expression the expression to find
			 * @param string the input string to search
			 * @param start the position at which searching begins
			 * @return the match result, or {@code null} if no match is found
			 */
			public static MatchResult						find(String expression, String string, int start)																	{return compile(expression).find(string, start);}
			/**
			 * Finds the first occurrence of the expression, starting at the specified position and reading in the specified direction.
			 *
			 * @param expression the expression to find
			 * @param string the input string to search
			 * @param start the position at which searching begins
			 * @param read {@code true} to read forward; {@code false} to read backward
			 * @return the match result, or {@code null} if no match is found
			 */
			public static MatchResult						find(String expression, String string, int start, boolean read)														{return compile(expression).find(string, start, read);}
		// Count
			/**
			 * Counts the non-overlapping occurrences of the expression in the input string.
			 *
			 * @param expression the expression to count
			 * @param string the input string to search
			 * @return the number of matches found
			 */
			public static int								count(String expression, String string)																				{return compile(expression).count(string);}
			/**
			 * Counts the non-overlapping occurrences of the expression, starting at the specified position.
			 *
			 * @param expression the expression to count
			 * @param string the input string to search
			 * @param start the position at which searching begins
			 * @return the number of matches found
			 */
			public static int								count(String expression, String string, int start)																	{return compile(expression).count(string, start);}
			/**
			 * Counts the non-overlapping occurrences of the expression, starting at the specified position and reading in the specified direction.
			 *
			 * @param expression the expression to count
			 * @param string the input string to search
			 * @param start the position at which searching begins
			 * @param read {@code true} to read forward; {@code false} to read backward
			 * @return the number of matches found
			 */
			public static int								count(String expression, String string, int start, boolean read)													{return compile(expression).count(string, start, read);}
		// Count Overlapping
			/**
			 * Counts all occurrences of the expression in the input string, including overlapping matches.
			 *
			 * @param expression the expression to count
			 * @param string the input string to search
			 * @return the number of matches found
			 */
			public static int								countOverlapping(String expression, String string)																	{return compile(expression).countOverlapping(string);}
			/**
			 * Counts all occurrences of the expression, including overlapping matches, starting at the specified position.
			 *
			 * @param expression the expression to count
			 * @param string the input string to search
			 * @param start the position at which searching begins
			 * @return the number of matches found
			 */
			public static int								countOverlapping(String expression, String string, int start)														{return compile(expression).countOverlapping(string, start);}
			/**
			 * Counts all occurrences of the expression, including overlapping matches, starting at the specified position and reading in the specified direction.
			 *
			 * @param expression the expression to count
			 * @param string the input string to search
			 * @param start the position at which searching begins
			 * @param read {@code true} to read forward; {@code false} to read backward
			 * @return the number of matches found
			 */
			public static int								countOverlapping(String expression, String string, int start, boolean read)											{return compile(expression).countOverlapping(string, start, read);}
		// Before
			/**
			 * Returns the portion of the input string before the first match of the expression.
			 *
			 * @param expression the expression to search for
			 * @param string the input string to search
			 * @return the portion of the input string preceding the match
			 */
			public static String							before(String expression, String string)																			{return compile(expression).before(string);}
			/**
			 * Returns the portion of the input string before the first match, searching from the specified position.
			 *
			 * @param expression the expression to search for
			 * @param string the input string to search
			 * @param start the position at which searching begins
			 * @return the portion of the input string preceding the match
			 */
			public static String							before(String expression, String string, int start)																	{return compile(expression).before(string, start);}
			/**
			 * Returns the portion of the input string before the first match, searching from the specified position and in the specified direction.
			 *
			 * @param expression the expression to search for
			 * @param string the input string to search
			 * @param start the position at which searching begins
			 * @param read {@code true} to read forward; {@code false} to read backward
			 * @return the portion of the input string preceding the match
			 */
			public static String							before(String expression, String string, int start, boolean read)													{return compile(expression).before(string, start, read);}
		// After
			/**
			 * Returns the portion of the input string after the first match of the expression.
			 *
			 * @param expression the expression to search for
			 * @param string the input string to search
			 * @return the portion of the input string following the match
			 */
			public static String							after(String expression, String string)																				{return compile(expression).after(string);}
			/**
			 * Returns the portion of the input string after the first match, searching from the specified position.
			 *
			 * @param expression the expression to search for
			 * @param string the input string to search
			 * @param start the position at which searching begins
			 * @return the portion of the input string following the match
			 */
			public static String							after(String expression, String string, int start)																	{return compile(expression).after(string, start);}
			/**
			 * Returns the portion of the input string after the first match, searching from the specified position and in the specified direction.
			 *
			 * @param expression the expression to search for
			 * @param string the input string to search
			 * @param start the position at which searching begins
			 * @param read {@code true} to read forward; {@code false} to read backward
			 * @return the portion of the input string following the match
			 */
			public static String							after(String expression, String string, int start, boolean read)													{return compile(expression).after(string, start, read);}
		// Find Iterator
			/**
			 * Creates an iterator over the non-overlapping matches of the expression in the input string.
			 *
			 * @param expression the expression to find
			 * @param string the input string to search
			 * @return an iterator over the matches
			 */
			public static Pattern.FindIterator				findIterator(String expression, String string)																		{return compile(expression).findIterator(string);}
			/**
			 * Creates an iterator over the non-overlapping matches, starting at the specified position.
			 *
			 * @param expression the expression to find
			 * @param string the input string to search
			 * @param start the position at which searching begins
			 * @return an iterator over the matches
			 */
			public static Pattern.FindIterator				findIterator(String expression, String string, int start)															{return compile(expression).findIterator(string, start);}
			/**
			 * Creates an iterator over the non-overlapping matches, starting at the specified position and stopping at the specified limit.
			 *
			 * @param expression the expression to find
			 * @param string the input string to search
			 * @param start the position at which searching begins
			 * @param limit the maximum number of matches to return
			 * @return an iterator over the matches
			 */
			public static Pattern.FindIterator				findIterator(String expression, String string, int start, int limit)												{return compile(expression).findIterator(string, start, limit);}
			/**
			 * Creates an iterator over the non-overlapping matches, starting at the specified position, stopping at the specified limit, and reading in the specified direction.
			 *
			 * @param expression the expression to find
			 * @param string the input string to search
			 * @param start the position at which searching begins
			 * @param limit the maximum number of matches to return
			 * @param read {@code true} to read forward; {@code false} to read backward
			 * @return an iterator over the matches
			 */
			public static Pattern.FindIterator				findIterator(String expression, String string, int start, int limit, boolean read)									{return compile(expression).findIterator(string, start, limit, read);}
		// Find All
			/**
			 * Finds all non-overlapping occurrences of the expression in the input string.
			 *
			 * @param expression the expression to find
			 * @param string the input string to search
			 * @return an array containing the match results
			 */
			public static MatchResult[]						findAll(String expression, String string)																			{return compile(expression).findAll(string);}
			/**
			 * Finds all non-overlapping occurrences, starting at the specified position.
			 *
			 * @param expression the expression to find
			 * @param string the input string to search
			 * @param start the position at which searching begins
			 * @return an array containing the match results
			 */
			public static MatchResult[]						findAll(String expression, String string, int start)																{return compile(expression).findAll(string, start);}
			/**
			 * Finds all non-overlapping occurrences, starting at the specified position and stopping at the specified limit.
			 *
			 * @param expression the expression to find
			 * @param string the input string to search
			 * @param start the position at which searching begins
			 * @param limit the maximum number of matches to return
			 * @return an array containing the match results
			 */
			public static MatchResult[]						findAll(String expression, String string, int start, int limit)														{return compile(expression).findAll(string, start, limit);}
			/**
			 * Finds all non-overlapping occurrences, starting at the specified position, stopping at the specified limit, and reading in the specified direction.
			 *
			 * @param expression the expression to find
			 * @param string the input string to search
			 * @param start the position at which searching begins
			 * @param limit the maximum number of matches to return
			 * @param read {@code true} to read forward; {@code false} to read backward
			 * @return an array containing the match results
			 */
			public static MatchResult[]						findAll(String expression, String string, int start, int limit, boolean read)										{return compile(expression).findAll(string, start, limit, read);}
		// Overlapping Find Iterator
			/**
			 * Creates an iterator over all matches of the expression, including overlapping matches.
			 *
			 * @param expression the expression to find
			 * @param string the input string to search
			 * @return an iterator over the matches
			 */
			public static Pattern.OverlappingFindIterator	overlappingFindIterator(String expression, String string)															{return compile(expression).overlappingFindIterator(string);}
			/**
			 * Creates an iterator over all matches, including overlapping matches, starting at the specified position.
			 *
			 * @param expression the expression to find
			 * @param string the input string to search
			 * @param start the position at which searching begins
			 * @return an iterator over the matches
			 */
			public static Pattern.OverlappingFindIterator	overlappingFindIterator(String expression, String string, int start)												{return compile(expression).overlappingFindIterator(string, start);}
			/**
			 * Creates an iterator over all matches, including overlapping matches, starting at the specified position and stopping at the specified limit.
			 *
			 * @param expression the expression to find
			 * @param string the input string to search
			 * @param start the position at which searching begins
			 * @param limit the maximum number of matches to return
			 * @return an iterator over the matches
			 */
			public static Pattern.OverlappingFindIterator	overlappingFindIterator(String expression, String string, int start, int limit)										{return compile(expression).overlappingFindIterator(string, start, limit);}
			/**
			 * Creates an iterator over all matches, including overlapping matches, starting at the specified position, stopping at the specified limit, and reading in the specified direction.
			 *
			 * @param expression the expression to find
			 * @param string the input string to search
			 * @param start the position at which searching begins
			 * @param limit the maximum number of matches to return
			 * @param read {@code true} to read forward; {@code false} to read backward
			 * @return an iterator over the matches
			 */
			public static Pattern.OverlappingFindIterator	overlappingFindIterator(String expression, String string, int start, int limit, boolean read) 						{return compile(expression).overlappingFindIterator(string, start, limit, read);}
		// Find All Overlapping
			/**
			 * Finds all occurrences of the expression in the input string, including overlapping matches.
			 *
			 * @param expression the expression to find
			 * @param string the input string to search
			 * @return an array containing the match results
			 */
			public static MatchResult[]						findAllOverlapping(String expression, String string)										  						{return compile(expression).findAllOverlapping(string);}
			/**
			 * Finds all occurrences, including overlapping matches, starting at the specified position.
			 *
			 * @param expression the expression to find
			 * @param string the input string to search
			 * @param start the position at which searching begins
			 * @return an array containing the match results
			 */
			public static MatchResult[]						findAllOverlapping(String expression, String string, int start)														{return compile(expression).findAllOverlapping(string, start);}
			/**
			 * Finds all occurrences, including overlapping matches, starting at the specified position and stopping at the specified limit.
			 *
			 * @param expression the expression to find
			 * @param string the input string to search
			 * @param start the position at which searching begins
			 * @param limit the maximum number of matches to return
			 * @return an array containing the match results
			 */
			public static MatchResult[]						findAllOverlapping(String expression, String string, int start, int limit)											{return compile(expression).findAllOverlapping(string, start, limit);}
			/**
			 * Finds all occurrences, including overlapping matches, starting at the specified position, stopping at the specified limit, and reading in the specified direction.
			 *
			 * @param expression the expression to find
			 * @param string the input string to search
			 * @param start the position at which searching begins
			 * @param limit the maximum number of matches to return
			 * @param read {@code true} to read forward; {@code false} to read backward
			 * @return an array containing the match results
			 */
			public static MatchResult[]						findAllOverlapping(String expression, String string, int start, int limit, boolean read)							{return compile(expression).findAllOverlapping(string, start, limit, read);}
		// Split Iterator
			/**
			 * Creates an iterator over the portions of the input string separated by matches of the expression.
			 *
			 * @param expression the delimiter expression
			 * @param string the input string to split
			 * @return an iterator over the resulting portions
			 */
			public static Pattern.SplitIterator				splitIterator(String expression, String string)																		{return compile(expression).splitIterator(string);}
			/**
			 * Creates an iterator over the portions separated by matches, starting at the specified position.
			 *
			 * @param expression the delimiter expression
			 * @param string the input string to split
			 * @param start the position at which splitting begins
			 * @return an iterator over the resulting portions
			 */
			public static Pattern.SplitIterator				splitIterator(String expression, String string, int start)															{return compile(expression).splitIterator(string, start);}
			/**
			 * Creates an iterator over the portions separated by matches, starting at the specified position and stopping at the specified limit.
			 *
			 * @param expression the delimiter expression
			 * @param string the input string to split
			 * @param start the position at which splitting begins
			 * @param limit the maximum number of portions to return
			 * @return an iterator over the resulting portions
			 */
			public static Pattern.SplitIterator				splitIterator(String expression, String string, int start, int limit)												{return compile(expression).splitIterator(string, start, limit);}
			/**
			 * Creates an iterator over the portions separated by matches, starting at the specified position, stopping at the specified limit, and reading in the specified direction.
			 *
			 * @param expression the delimiter expression
			 * @param string the input string to split
			 * @param start the position at which splitting begins
			 * @param limit the maximum number of portions to return
			 * @param read {@code true} to read forward; {@code false} to read backward
			 * @return an iterator over the resulting portions
			 */
			public static Pattern.SplitIterator				splitIterator(String expression, String string, int start, int limit, boolean read)									{return compile(expression).splitIterator(string, start, limit, read);}
		// Split
			/**
			 * Splits the input string at matches of the expression.
			 *
			 * @param expression the delimiter expression
			 * @param string the input string to split
			 * @return an array containing the resulting portions
			 */
			public static String[]							split(String expression, String string)																				{return compile(expression).split(string);}
			/**
			 * Splits the input string at matches, starting at the specified position.
			 *
			 * @param expression the delimiter expression
			 * @param string the input string to split
			 * @param start the position at which splitting begins
			 * @return an array containing the resulting portions
			 */
			public static String[]							split(String expression, String string, int start)																	{return compile(expression).split(string, start);}
			/**
			 * Splits the input string at matches, starting at the specified position and stopping at the specified limit.
			 *
			 * @param expression the delimiter expression
			 * @param string the input string to split
			 * @param start the position at which splitting begins
			 * @param limit the maximum number of portions to return
			 * @return an array containing the resulting portions
			 */
			public static String[]							split(String expression, String string, int start, int limit)														{return compile(expression).split(string, start, limit);}
			/**
			 * Splits the input string at matches, starting at the specified position, stopping at the specified limit, and reading in the specified direction.
			 *
			 * @param expression the delimiter expression
			 * @param string the input string to split
			 * @param start the position at which splitting begins
			 * @param limit the maximum number of portions to return
			 * @param read {@code true} to read forward; {@code false} to read backward
			 * @return an array containing the resulting portions
			 */
			public static String[]							split(String expression, String string, int start, int limit, boolean read)											{return compile(expression).split(string, start, limit, read);}
		// Token Iterator
			/**
			 * Creates an iterator over the tokens produced by the expression.
			 *
			 * @param expression the token expression
			 * @param string the input string to tokenize
			 * @return an iterator over the tokens
			 */
			public static Pattern.TokenIterator				tokenIterator(String expression, String string)																		{return compile(expression).tokenIterator(string);}
			/**
			 * Creates an iterator over the tokens, starting at the specified position.
			 *
			 * @param expression the token expression
			 * @param string the input string to tokenize
			 * @param start the position at which tokenization begins
			 * @return an iterator over the tokens
			 */
			public static Pattern.TokenIterator				tokenIterator(String expression, String string, int start)															{return compile(expression).tokenIterator(string, start);}
			/**
			 * Creates an iterator over the tokens, starting at the specified position and stopping at the specified limit.
			 *
			 * @param expression the token expression
			 * @param string the input string to tokenize
			 * @param start the position at which tokenization begins
			 * @param limit the maximum number of tokens to return
			 * @return an iterator over the tokens
			 */
			public static Pattern.TokenIterator				tokenIterator(String expression, String string, int start, int limit)												{return compile(expression).tokenIterator(string, start, limit);}
			/**
			 * Creates an iterator over the tokens, starting at the specified position, stopping at the specified limit, and reading in the specified direction.
			 *
			 * @param expression the token expression
			 * @param string the input string to tokenize
			 * @param start the position at which tokenization begins
			 * @param limit the maximum number of tokens to return
			 * @param read {@code true} to read forward; {@code false} to read backward
			 * @return an iterator over the tokens
			 */
			public static Pattern.TokenIterator				tokenIterator(String expression, String string, int start, int limit, boolean read)									{return compile(expression).tokenIterator(string, start, limit, read);}
		// Tokenize
			/**
			 * Tokenizes the input string using the expression.
			 *
			 * @param expression the token expression
			 * @param string the input string to tokenize
			 * @return an array containing the resulting tokens
			 */
			public static Pattern.Token[]					tokenize(String expression, String string)																			{return compile(expression).tokenize(string);}
			/**
			 * Tokenizes the input string using the expression, starting at the specified position.
			 *
			 * @param expression the token expression
			 * @param string the input string to tokenize
			 * @param start the position at which tokenization begins
			 * @return an array containing the resulting tokens
			 */
			public static Pattern.Token[]					tokenize(String expression, String string, int start)																{return compile(expression).tokenize(string, start);}
			/**
			 * Tokenizes the input string using the expression, starting at the specified position and stopping at the specified limit.
			 *
			 * @param expression the token expression
			 * @param string the input string to tokenize
			 * @param start the position at which tokenization begins
			 * @param limit the maximum number of tokens to return
			 * @return an array containing the resulting tokens
			 */
			public static Pattern.Token[]					tokenize(String expression, String string, int start, int limit)													{return compile(expression).tokenize(string, start, limit);}
			/**
			 * Tokenizes the input string using the expression, starting at the specified position, stopping at the specified limit, and reading in the specified direction.
			 *
			 * @param expression the token expression
			 * @param string the input string to tokenize
			 * @param start the position at which tokenization begins
			 * @param limit the maximum number of tokens to return
			 * @param read {@code true} to read forward; {@code false} to read backward
			 * @return an array containing the resulting tokens
			 */
			public static Pattern.Token[]					tokenize(String expression, String string, int start, int limit, boolean read)										{return compile(expression).tokenize(string, start, limit, read);}
		// Replace
			/**
			 * Replaces matches of the expression using a function that receives each match result.
			 *
			 * @param expression the expression to match
			 * @param string the input string to process
			 * @param func the function used to produce replacement text for each match
			 * @return the resulting string
			 */
			public static String							replace(String expression, String string, Function<MatchResult, String> func)										{return compile(expression).replace(string, func);}
			/**
			 * Replaces matches using a function, beginning the search at the specified position.
			 *
			 * @param expression the expression to match
			 * @param string the input string to process
			 * @param func the function used to produce replacement text for each match
			 * @param start the position at which searching begins
			 * @return the resulting string
			 */
			public static String							replace(String expression, String string, Function<MatchResult, String> func, int start)							{return compile(expression).replace(string, func, start);}
			/**
			 * Replaces matches using a function, beginning at the specified position and stopping at the specified limit.
			 *
			 * @param expression the expression to match
			 * @param string the input string to process
			 * @param func the function used to produce replacement text for each match
			 * @param start the position at which searching begins
			 * @param limit the maximum number of matches to replace
			 * @return the resulting string
			 */
			public static String							replace(String expression, String string, Function<MatchResult, String> func, int start, int limit)					{return compile(expression).replace(string, func, start, limit);}
			/**
			 * Replaces matches using a function, beginning at the specified position, stopping at the specified limit, and reading in the specified direction.
			 *
			 * @param expression the expression to match
			 * @param string the input string to process
			 * @param func the function used to produce replacement text for each match
			 * @param start the position at which searching begins
			 * @param limit the maximum number of matches to replace
			 * @param read {@code true} to read forward; {@code false} to read backward
			 * @return the resulting string
			 */
			public static String							replace(String expression, String string, Function<MatchResult, String> func, int start, int limit, boolean read) 	{return compile(expression).replace(string, func, start, limit, read);}
			/**
			 * Replaces matches using a compiled replacement expression.
			 *
			 * @param expression the expression to match
			 * @param string the input string to process
			 * @param replacement the compiled replacement to apply
			 * @return the resulting string
			 */
			public static String							replace(String expression, String string, Replacement replacement)                                     				{return compile(expression).replace(string, replacement);}
			/**
			 * Replaces matches using a compiled replacement expression, beginning the search at the specified position.
			 *
			 * @param expression the expression to match
			 * @param string the input string to process
			 * @param replacement the compiled replacement to apply
			 * @param start the position at which searching begins
			 * @return the resulting string
			 */
			public static String							replace(String expression, String string, Replacement replacement, int start)                          				{return compile(expression).replace(string, replacement, start);}
			/**
			 * Replaces matches using a compiled replacement expression, beginning at the specified position and stopping at the specified limit.
			 *
			 * @param expression the expression to match
			 * @param string the input string to process
			 * @param replacement the compiled replacement to apply
			 * @param start the position at which searching begins
			 * @param limit the maximum number of matches to replace
			 * @return the resulting string
			 */
			public static String							replace(String expression, String string, Replacement replacement, int start, int limit)               				{return compile(expression).replace(string, replacement, start, limit);}
			/**
			 * Replaces matches using a compiled replacement expression, beginning at the specified position, stopping at the specified limit, and reading in the specified direction.
			 *
			 * @param expression the expression to match
			 * @param string the input string to process
			 * @param replacement the compiled replacement to apply
			 * @param start the position at which searching begins
			 * @param limit the maximum number of matches to replace
			 * @param read {@code true} to read forward; {@code false} to read backward
			 * @return the resulting string
			 */
			public static String							replace(String expression, String string, Replacement replacement, int start, int limit, boolean read) 				{return compile(expression).replace(string, replacement, start, limit, read);}
			/**
			 * Replaces matches using a replacement expression string.
			 *
			 * @param expression the expression to match
			 * @param string the input string to process
			 * @param replacement the replacement expression
			 * @return the resulting string
			 */
			public static String							replace(String expression, String string, String replacement)                                          				{return compile(expression).replace(string, replacement);}
			/**
			 * Replaces matches using a replacement expression string, beginning the search at the specified position.
			 *
			 * @param expression the expression to match
			 * @param string the input string to process
			 * @param replacement the replacement expression
			 * @param start the position at which searching begins
			 * @return the resulting string
			 */
			public static String							replace(String expression, String string, String replacement, int start)                               				{return compile(expression).replace(string, replacement, start);}
			/**
			 * Replaces matches using a replacement expression string, beginning at the specified position and stopping at the specified limit.
			 *
			 * @param expression the expression to match
			 * @param string the input string to process
			 * @param replacement the replacement expression
			 * @param start the position at which searching begins
			 * @param limit the maximum number of matches to replace
			 * @return the resulting string
			 */
			public static String							replace(String expression, String string, String replacement, int start, int limit)                    				{return compile(expression).replace(string, replacement, start, limit);}
			/**
			 * Replaces matches using a replacement expression string, beginning at the specified position, stopping at the specified limit, and reading in the specified direction.
			 *
			 * @param expression the expression to match
			 * @param string the input string to process
			 * @param replacement the replacement expression
			 * @param start the position at which searching begins
			 * @param limit the maximum number of matches to replace
			 * @param read {@code true} to read forward; {@code false} to read backward
			 * @return the resulting string
			 */
			public static String							replace(String expression, String string, String replacement, int start, int limit, boolean read)      				{return compile(expression).replace(string, replacement, start, limit, read);}
	// Constants
		private static final String VALID_NAME_CHARS = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789_-";
		private static final int ERROR_CONTEXT_WIDTH = 5;
	
	// Compatibility and Tooling
		private static boolean equalsIgnoreCase(int a, int b) {
			return a == b || Character.toLowerCase(a) == Character.toLowerCase(b) || Character.toUpperCase(a) == Character.toUpperCase(b);
		}
		private static boolean equalsIgnoreCase(String a, String b) {
			if (a.equals(b)) return true;
			String aLower = a.toLowerCase();
			String aUpper = a.toUpperCase();
			String bLower = b.toLowerCase();
			String bUpper = b.toUpperCase();
			return aLower.equals(bLower) || aUpper.equals(bUpper);
		}
		private static abstract class CompileContext {
			protected final String expression;
			protected int last;
			protected int pos = 0;

			protected CompileContext(String expression) {
				this.expression = expression;
			}
			protected boolean inRange() {
				return pos < expression.length();
			}
			protected <E extends Throwable> int Read(String chars, E error) throws E {
				if (!inRange()) if (error == null) return -1; else throw error;
				last = expression.codePointAt(pos);
				if (chars != null && chars.indexOf(last) == -1) {return -1;} else {pos += Character.charCount(last); return last;}
			}
			protected <E extends Throwable> boolean Match(String chars, E error) throws E {
				return Read(chars, error) != -1;
			}
			protected String ReadWhile(String chars) {
				StringBuilder buffer = new StringBuilder();
				while (inRange()) {
					if (Match(chars, null)) buffer.appendCodePoint(last); else break;
				}
				return buffer.toString();
			}
			protected boolean MatchSeq(String seq) {
				if (expression.startsWith(seq, pos)) {pos+=seq.length(); return true;} else return false;
			}
			protected <E extends Throwable> void AssertLength(E error) throws E {
				if (!inRange()) throw error;
			}
			protected <E extends Throwable> void AssertChar(String chars, E error) throws E {
				if (!Match(chars, null)) throw error;
			}
		}
		private static class PatternCompiler {
			private static class PatternCompileContext extends CompileContext {
				private final Map<Object, Function<MatchContext, String>> functions = new HashMap<>();
				private final Map<Object, Expression<?>> subroutines = new HashMap<>();
				private final Map<Object, Group> captures = new HashMap<>();
				private final Map<Object, int[]> groups = new HashMap<>();
				private final Map<Object, RecExUnknownFunctionException> functions_referenced  = new HashMap<>();
				private final Map<Object, RecExUnknownSubroutineException> subroutines_referenced = new HashMap<>();
				private final Map<Object, RecExUnknownCaptureGroupException> captures_referenced  = new HashMap<>();
				private int counter = 1;

				private PatternCompileContext(String expression) {
					super(expression);
					this.captures.put(0, null);
				}

				private MatchContext getMatchContextFrom() {
					return new MatchContext(subroutines, captures, functions);
				}

				private void validateFunctionReferences() {
					for (Map.Entry<Object, RecExUnknownFunctionException> entry : functions_referenced.entrySet()) {
						if (!functions.containsKey(entry.getKey())) throw entry.getValue();
					}
				}

				private void validateSubroutineReferences() {
					for (Map.Entry<Object, RecExUnknownSubroutineException> entry : subroutines_referenced.entrySet()) {
						if (!subroutines.containsKey(entry.getKey())) throw entry.getValue();
					}
				}

				private void validateCaptureReferences() {
					for (Map.Entry<Object, RecExUnknownCaptureGroupException> entry : captures_referenced.entrySet()) {
						if (!captures.containsKey(entry.getKey())) throw entry.getValue();
					}
				}

				private void putFunc(Object name, Function<MatchContext,String> function) {
					functions.put(name, function);
				}

			}
			private static Group compile(PatternCompileContext context, Flags flags, boolean isRoot, boolean isCapturing, boolean isFrame, Frame thisFrame, Frame thisCaller) {
				ArrayList<Group> alts = new ArrayList<>();
				ArrayList<Expression<?>> exps = new ArrayList<>();
				boolean isAltStatic = !isCapturing;
				boolean isGroupStatic = true;
				loop:while (context.inRange()) {
					switch (context.Read(null, null)) {
						case '^': exps.add(new StartAnchor()); break;
						case '$': exps.add(new EndAnchor()); break;
						case '.': exps.add(new Dot()); break;
						case '\\': exps.add(AssertEscape(GetEscape(context.Read(null, new RecExIncompleteEscapeSequenceException(context.expression, context.pos))), new RecExInvalidEscapeSequenceException(context.expression, context.pos - 1))); break;
						case ']': throw new RecExUnopenedClassException(context.expression, context.pos - 1);
						case '}': throw new RecExUnopenedExplicitQuantifierException(context.expression, context.pos - 1);
						case '<': throw new RecExInvalidNameStartException(context.expression, context.pos - 1);
						case '>': throw new RecExUnopenedNameException(context.expression, context.pos - 1);
						case '|': {
							alts.add(new Group(exps, flags, false, false, false, isAltStatic, thisFrame, thisCaller));
							exps = new ArrayList<>();
							isGroupStatic = false;
							isAltStatic = !isCapturing;
							break;
						}
						case '[': {
							int class_start = context.pos - 1;
							int range_start = context.pos;
							int last_start = context.pos;
							boolean invert = context.Match("^", null);
							Expression<?> push = null;
							CharacterRange openRange = null;
							ArrayList<Expression<?>> set = new ArrayList<>();
							block:while (true) {
								switch (context.Read(null, new RecExUnclosedClassException(context.expression, class_start, context.pos))) {
									case ']': {
										if (openRange != null) throw new RecExUnfinishedClassRangeException(context.expression, context.pos - 1);
										break block;
									}
									case '-': {
										if (openRange != null) throw new RecExDoubleClassRangeOperatorException(context.expression, range_start, context.pos - 1);
										Expression<?> last = AssertLookBack(set, new RecExUnstartedClassRangeException(context.expression, context.pos - 1));
										if (last instanceof CharacterRange) throw new RecExDoubleClassRangeOperatorException(context.expression, range_start, context.pos - 1);
										if (!(last instanceof Literal lit)) throw new RecExClassInvalidRangeStartException(context.expression, last_start, context.pos - 2);
										range_start = last_start;
										int start = lit.getValue();
										set.removeLast();
										push = openRange = new CharacterRange(start);
										set.add(push);
										continue block;
									}
									case '\\': {
										last_start = context.pos - 1;
										push = AssertEscape(GetEscape(context.Read(null, new RecExIncompleteEscapeSequenceException(context.expression, context.pos))), new RecExInvalidEscapeSequenceException(context.expression, context.pos - 1)); break;
									}
									default: {
										last_start = context.pos - 1;
										push = new Literal(context.last); break;
									}
								}
								if (openRange == null) {
									set.add(push);
								} else {
									if (!(push instanceof Literal lit)) throw new RecExClassInvalidRangeFinishException(context.expression, last_start, context.pos - 1);
									int end = lit.getValue();
									if (openRange.start == end) throw new RecExZeroLengthClassRangeException(context.expression, range_start, context.pos);
									if (openRange.start > end) throw new RecExDescendingClassRangeException(context.expression, range_start, context.pos);
									openRange.finish(end);
									openRange = null;
								}
							}
							if (set.isEmpty()) throw new RecExBlankClassException(context.expression, class_start, context.pos);
							exps.add(new CharacterClass(set, invert));
							break;
						}
						case '{', '?', '+', '*': {
							isAltStatic = false;
							int quantifier_start = context.pos - 1;
							int c = context.last;
							Expression<?> last = AssertLookBack(exps, new RecExQuantifierNoTargetException(context.expression, quantifier_start));
							if (last instanceof SubroutineDefinition) throw new RecExQuantifiedSubroutineDefinitionException(context.expression, quantifier_start);
							if (last instanceof ZeroWidth) throw new RecExQuantifiedZeroWidthTargetException(context.expression, quantifier_start);
							if (last instanceof Quantifier) throw new RecExDoubleQuantifierException(context.expression, quantifier_start);
							boolean greedy = flags.Flagged("l"); // checks for L/l flag to be off (l means off, L means on)
							boolean possessive = false;
							Expression<?> exp = null;
							ArrayList<RangeElement> ranges = null;
							if (c == '{') {
								ranges = new ArrayList<>();
								int startPos = context.pos;
								String content = context.ReadWhile("0123456789,-");
								context.AssertLength(new RecExUnclosedExplicitQuantifierException(context.expression, quantifier_start, context.pos));
								context.AssertChar("}", new RecExInvalidCharacterInExplicitQuantifierException(context.expression, quantifier_start, context.pos));
								if (content.isEmpty()) throw new RecExBlankExplicitQuantifierException(context.expression, quantifier_start, context.pos);
								String[] values = content.split(",", -1);
								int relativePos = startPos;
								for (String value : values) {
									if (value.isEmpty()) throw new RecExEmptyExplicitQuantifierItemException(context.expression, relativePos);
									String[] parts = value.split("-", -1);
									RangeElement element;
									int start;
									int end;
									if (parts.length > 2) throw new RecExDoubleExplicitQuantifierRangeOperatorException(context.expression, relativePos, relativePos + value.length());
									if (parts.length == 1) {
										try {start = end = Integer.parseInt(parts[0]);} catch (NumberFormatException e) {throw new RecExExplicitQuantifierCountOverflowException(context.expression, relativePos, relativePos + parts[0].length());}
										element = new RangeValue(start, relativePos, value.length());
									} else {
										try {start = parts[0].isEmpty() ? -1 : Integer.parseInt(parts[0]);} catch (NumberFormatException e) {throw new RecExExplicitQuantifierRangeStartOverflowException(context.expression, relativePos, relativePos + parts[0].length());}
										try {end = parts[1].isEmpty() ? -1 : Integer.parseInt(parts[1]);} catch (NumberFormatException e) {throw new RecExExplicitQuantifierRangeEndOverflowException(context.expression, relativePos + parts[0].length() + 1, relativePos + parts[0].length() + 1 + parts[1].length());}
										if (start == -1 && end == -1) throw new RecExUndefinedExplicitQuantifierRangeException(context.expression, relativePos);
										if (start == end) throw new RecExZeroLengthExplicitQuantifierRangeException(context.expression, relativePos, relativePos + value.length());
										if (end != -1 && start > end) throw new RecExDescendingExplicitQuantifierRangeException(context.expression, relativePos, relativePos + value.length());
										element = new RangeInterval(start, end, relativePos, value.length());
									}
									for (RangeElement range : ranges) if (range.overlaps(start, end)) throw new RecExOverlappingExplicitQuantifierRangeException(context.expression, relativePos, relativePos + value.length(), range.getPos(), range.getPos() + range.getLen());
									ranges.add(element);
									relativePos += value.length() + 1; // +1 to account for the ,
								}
							}
							switch (context.Read("~+?", null)) {
								case '~': possessive = true; // intentional fallthrough: atomic quantifiers are always greedy
								case '+': greedy = true; break;
								case '?': greedy = false; break;
							}
							switch (c) {
								case '?': exp = new QuestionQuantifier(exps.removeLast(), greedy);		 break;
								case '*': exp = new StarQuantifier(exps.removeLast(), greedy);			 break;
								case '+': exp = new PlusQuantifier(exps.removeLast(), greedy);			 break;
								case '{': exp = new ExplicitQuantifier(exps.removeLast(), greedy, ranges); break;
							}
							if (possessive) {exp = new AtomicGroup(exp);}
							exps.add(exp);
							break;
						}
						case '%', '@', '&': {
							isAltStatic = false;
							char type = (char) context.last;
							int idx = -1;
							int reference_start = context.pos - 1;
							Object name = null;
							int frameDepth = type == '&' ? context.ReadWhile("^").length() : 0;
							if (context.Match("<", new RecExIncompleteReferenceException(context.expression, reference_start, context.pos))) {
								int name_start = context.pos - 1;
								name = context.ReadWhile(RecEx.VALID_NAME_CHARS);
								context.AssertLength(new RecExUnclosedReferenceNameException(context.expression, name_start, context.pos));
								context.AssertChar(">", new RecExInvalidCharacterInReferenceNameException(context.expression, name_start, context.pos));
								if (((String) name).isBlank()) throw new RecExMissingReferenceNameException(context.expression, name_start, context.pos);
							} else {
								name = context.ReadWhile("0123456789");
								context.AssertLength(new RecExMissingReferenceTerminatorException(context.expression, reference_start, context.pos));
								context.AssertChar(";", new RecExInvalidReferenceNumberException(context.expression, reference_start, context.pos));
								if (((String) name).isEmpty()) throw new RecExMissingReferenceNumberException(context.expression, reference_start, context.pos);
								try {name = Integer.parseInt((String) name);} catch (NumberFormatException e) {throw new RecExReferenceNumberOverflowException(context.expression, reference_start + 1, context.pos - 1);}
							}
							switch (type) {
								case '%': {
									if (!context.functions_referenced.containsKey(name)) context.functions_referenced.put(name, new RecExUnknownFunctionException(context.expression, reference_start, context.pos));

									exps.add(new FunctionCall(name));
									break;
								}
								case '@': {
									if (!context.subroutines.containsKey(name) && !context.subroutines_referenced.containsKey(name)) context.subroutines_referenced.put(name, new RecExUnknownSubroutineException(context.expression, reference_start, context.pos));
									exps.add(new SubroutineCall(name));
									break;
								}
								case '&': {
									if (!context.captures.containsKey(name) && !context.captures_referenced.containsKey(name)) context.captures_referenced.put(name, new RecExUnknownCaptureGroupException(context.expression, reference_start, context.pos));
									if (context.Match("[", null)) {
										int index_start = context.pos - 1;
										boolean reversed = context.Match("-", null);
										String index = context.ReadWhile("0123456789");
										context.AssertLength(new RecExUnclosedBackReferenceIndexException(context.expression, index_start, context.pos));
										context.AssertChar("]", new RecExInvalidCharacterInBackReferenceIndexException(context.expression, index_start, context.pos));
										if (index.isEmpty()) throw new RecExMissingBackReferenceIndexException(context.expression, index_start, context.pos - 1);
										try {idx = Integer.parseInt(index);} catch (NumberFormatException e) {throw new RecExBackReferenceIndexOverflowException(context.expression, index_start + 1, context.pos - 1);}
										idx = reversed ? -idx : idx;
									}
									exps.add(new BackReference(name, idx, frameDepth));
									break;
								}
							}
							break;
						}
						case '(': { // Group syntax order is ([? [@ (subroutine)] [^ (frame)] [flags] [~ | >= | >! | <= | <! (behavior)] [<name>] (: | ; (capturing?))] (Expression))
							Object name = null;
							boolean subroutine = false;
							boolean frame = false;
							boolean capturing = flags.Flagged("C");
							Function<Group, Expression<?>> behavior = null;
							Flags flg = flags;
							int group_start = context.pos - 1;
							if (context.Match("?", null)) {
								subroutine = context.Match("@", null);
								frame = context.Match("^", null);
								flg = flags.Masked(context.ReadWhile(Flags.VALID_FLAGS));
								if (context.MatchSeq("~")) behavior = AtomicGroup::new;
								else if (context.MatchSeq(">=")) behavior = Lookahead::new;
								else if (context.MatchSeq(">!")) behavior = NegativeLookahead::new;
								else if (context.MatchSeq("<=")) behavior = Lookbehind::new;
								else if (context.MatchSeq("<!")) behavior = NegativeLookbehind::new;
								int name_start = context.pos;
								if (context.Match("<", null)) {
									name = context.ReadWhile(RecEx.VALID_NAME_CHARS);
									context.AssertLength(new RecExUnclosedGroupNameException(context.expression, name_start, context.pos));
									context.AssertChar(">", new RecExInvalidCharacterInGroupNameException(context.expression, name_start, context.pos));
									if (((String) name).isBlank()) throw new RecExBlankGroupNameException(context.expression, name_start, context.pos);
									if (context.groups.containsKey(name)) throw new RecExDuplicateGroupException(context.expression, context.groups.get(name), name_start, context.pos);
									context.groups.put(name, new int[] {name_start, context.pos});
								}
								context.AssertChar(":;", new RecExMissingGroupSettingTerminatorException(context.expression, group_start, context.pos));
								capturing = context.last == ';';
							}
							if (name == null && (subroutine || capturing)) {
								name = context.counter++;
								context.groups.put(name, null);
							}
							Group group = compile(context, flg, false, capturing, frame, frame ? new Frame(thisFrame) : thisFrame, thisFrame);
							isAltStatic = isAltStatic && group.isStatic;
							context.AssertChar(")", new RecExUnclosedGroupException(context.expression, group_start, context.pos));
							Expression<?> wrapper = behavior == null ? group : behavior.apply(group);
							if (subroutine) {
								context.subroutines.put(name, wrapper);
								exps.add(new SubroutineDefinition());
								if (flg.Flagged("R")) {
									exps.add(new SubroutineCall(name));
									isAltStatic = false;
								}
							} else {
								exps.add(wrapper);
							}
							if (capturing) context.captures.put(name, group);
							break;
						}
						case ')': {
							if (isRoot) throw new RecExUnopenedGroupException(context.expression, context.pos - 1);
							context.pos--;
							break loop;
						}
						case '#':
							if (flags.Flagged("X")) {
								while (true) {
									int c = context.Read(null, null);
									if (c == '\n') break;
									if (c == -1) break;
								}
								break;
							}
						case ' ', '\n', '\t', '\r': if (flags.Flagged("X")) break;
						default: exps.add(new Literal(context.last)); break;
					}
				}
				if (!alts.isEmpty()) {
					alts.add(new Group(exps, flags, false, false, false, isAltStatic, thisFrame, thisCaller));
					exps = new ArrayList<>();
					exps.add(new Alteration(alts));
				}
				isGroupStatic = isGroupStatic && isAltStatic;
				return new Group(exps, flags, isCapturing, isFrame, isRoot, isGroupStatic, thisFrame, thisCaller);
			}
			private static Expression<?> GetEscape(int c) {
				switch (c) {
					case 'd': return new Digit(false);
					case 'D': return new Digit(true);
					case 'w': return new Word(false);
					case 'W': return new Word(true);
					case 's': return new Whitespace(false);
					case 'S': return new Whitespace(true);
					case 'v': return new VerticalWhitespace(false);
					case 'V': return new VerticalWhitespace(true);
					case 'h': return new HorizontalWhitespace(false);
					case 'H': return new HorizontalWhitespace(true);
					case 'b': return new WordBoundary(false);
					case 'B': return new WordBoundary(true);
					case 'a': return new AbsoluteStart(false);
					case 'A': return new AbsoluteStart(true);
					case 'z': return new AbsoluteEnd(false);
					case 'Z': return new AbsoluteEnd(true);
					case 'n': return new Literal('\n');
					case 'r': return new Literal('\r');
					case 't': return new Literal('\t');
					case 'f': return new Literal('\f');
					case '0': return new Literal('\0');
					case '\\', '[', ']', '(', ')', '{', '}', '<', '>', '@', '&', '^', '$', '|', '?', '+', '*', '-', '~', '.', ' ', '#': return new Literal(c);
				}
				return null;
			}
			private static <T, E extends Throwable> T AssertLookBack(ArrayList<T> value, E error) throws E {
				if (value.isEmpty()) throw error;
				return value.lastElement();
			}
			protected static <T, E extends Throwable> T AssertEscape(T value, E error) throws E {
				if (value == null) throw error;
				return value;
			}
		}
		private static class ReplacementCompiler {
			private static class ReplacementCompileContext extends CompileContext {
				private final Map<Object, RecExUnknownCaptureGroupException> captures_referenced = new HashMap<>();
				private ReplacementCompileContext(String expression) {super(expression);}
			}
			private static ReplacementGroup compile(ReplacementCompileContext context, boolean root) {
				ArrayList<Part<?>> parts = new ArrayList<>();
				loop:while (context.inRange()) {
					switch (context.Read(null, null)) {
						case '&', '?': {
							char type = (char) context.last;
							int reference_start = context.pos - 1;
							int idx = -1;
							Object name = null;
							if (context.Match("<", new RecExIncompleteReferenceException(context.expression, reference_start, context.pos))) {
								int name_start = context.pos - 1;
								name = context.ReadWhile(RecEx.VALID_NAME_CHARS);
								context.AssertLength(new RecExUnclosedReferenceNameException(context.expression, name_start, context.pos));
								context.AssertChar(">", new RecExInvalidCharacterInReferenceNameException(context.expression, name_start, context.pos));
								if (((String) name).isBlank()) throw new RecExMissingReferenceNameException(context.expression, name_start, context.pos);
							} else {
								name = context.ReadWhile("0123456789");
								context.AssertLength(new RecExMissingReferenceTerminatorException(context.expression, reference_start, context.pos));
								context.AssertChar(";", new RecExInvalidReferenceNumberException(context.expression, reference_start, context.pos));
								if (((String) name).isEmpty()) throw new RecExMissingReferenceNumberException(context.expression, reference_start, context.pos);
								try {name = Integer.parseInt((String) name);} catch (NumberFormatException e) {throw new RecExReferenceNumberOverflowException(context.expression, reference_start + 1, context.pos - 1);}
							}
							if (context.Match("[", null)) {
								int index_start = context.pos - 1;
								boolean reversed = context.Match("-", null);
								String index = context.ReadWhile("0123456789");
								context.AssertLength(new RecExUnclosedBackReferenceIndexException(context.expression, index_start, context.pos));
								context.AssertChar("]", new RecExInvalidCharacterInBackReferenceIndexException(context.expression, index_start, context.pos));
								if (index.isEmpty()) throw new RecExMissingBackReferenceIndexException(context.expression, index_start, context.pos - 1);
								try {idx = Integer.parseInt(index);} catch (NumberFormatException e) {throw new RecExBackReferenceIndexOverflowException(context.expression, index_start + 1, context.pos - 1);}
								idx = reversed ? -idx : idx;
							}
							if (!context.captures_referenced.containsKey(name)) context.captures_referenced.put(name, new RecExUnknownCaptureGroupException(context.expression, reference_start, context.pos));
							switch (type) {
								case '&': parts.add(new Reference(name, idx)); break;
								case '?': {
									if (parts.isEmpty()) throw new RecExConditionalNoTargetException(context.expression, reference_start, context.pos);
									else if (parts.lastElement() instanceof PartGroup) parts.add(new IfElseBlock().pushGroup((PartGroup<?>) parts.removeLast()).pushCondition(new ReferenceCheck(name, idx)));
									else if (parts.lastElement() instanceof IfElseBlock last)
										if (last.conditionNext()) last.pushCondition(new ReferenceCheck(name, idx));
										else throw new RecExDoubleConditionalException(context.expression, reference_start, context.pos);
									else throw new RecExConditionalInvalidTargetException(context.expression, reference_start, context.pos);
									break;
								}
							}
							 break;
						}
						case '(': {
							int group_start = context.pos - 1;
							Function<ReplacementGroup, PartGroup<?>> behavior = null;
							switch (context.Read("+-*", null)) {
								case '+': behavior = UpperCasingGroup::new; break;
								case '-': behavior = LowerCasingGroup::new; break;
								case '*': behavior = ReversingGroup::new;   break;
							}
							ReplacementGroup group = ReplacementCompiler.compile(context, false);
							context.AssertChar(")", new RecExUnclosedGroupException(context.expression, group_start, context.pos));
							PartGroup<?> wrapper = behavior == null ? group : behavior.apply(group);
							if (!parts.isEmpty() && parts.lastElement() instanceof IfElseBlock last && last.groupNext()) last.pushGroup(wrapper);
							else parts.add(wrapper);
							break;
						}
						case ')': {
							if (root) throw new RecExUnopenedGroupException(context.expression, context.pos - 1);
							context.pos--;
							break loop;
						}
						case '\\': {
							switch (context.Read(null, new RecExIncompleteEscapeSequenceException(context.expression, context.pos))) {
								case 'n': context.last = '\n'; break;
        						case 'r': context.last = '\r'; break;
        						case 't': context.last = '\t'; break;
        						case 'f': context.last = '\f'; break;
        						case '0': context.last = '\0'; break;
								case '\\', '&', '?', '(', ')': break;
								default: throw new RecExInvalidEscapeSequenceException(context.expression, context.pos - 1);
							}
						}
						default: {
							if (!parts.isEmpty() && parts.lastElement() instanceof Text last) last.push(context.last);
							else parts.add(new Text(context.last));
						}
					}
				}
				return new ReplacementGroup(parts);
			}
		}
		private static class Flags { // Bitmask flag manager: uppercase characters set bits (ON), lowercase characters clear bits (OFF).
			private final byte value;
			private Flags(byte value) {this.value = value;}
			private boolean Flagged(String flags) {
				byte[] result = Masks(flags);
				byte on = result[0];
				byte off = result[1];
				return (value & on) == on && (value & off) == 0;
			}
			private Flags Masked(String flags) {
				byte[] result = Masks(flags);
				byte on = result[0];
				byte off = result[1];
				return new Flags((byte) ((value | on) & ~off));
			}
			private static byte[] Masks(String flags) {
				byte on = 0b00000000;
				byte off = 0b00000000;
				for (int i = 0; i < flags.length(); i++) {
					char c = flags.charAt(i);

					if (!FLAGS.containsKey(Character.toUpperCase(c))) throw new RecExInvalidFlagException(flags, i);
					if (Character.isUpperCase(c)) {
						on |= FLAGS.get(c);
					} else {
						off |= FLAGS.get(Character.toUpperCase(c));
					}
				}
				return new byte[] {on, off};
			}
			public static final Map<Character, Byte> FLAGS = Map.of(
				'I', (byte) 0b00000001,
				'M', (byte) 0b00000010,
				'S', (byte) 0b00000100,
				'U', (byte) 0b00001000,
				'X', (byte) 0b00010000,
				'C', (byte) 0b00100000,
				'L', (byte) 0b01000000,
				'R', (byte) 0b10000000
			);
			public static final String VALID_FLAGS = "imsuxclrIMSUXCLR";
		}
		protected static class ArrayList<E> extends java.util.ArrayList<E> { // Extended ArrayList supporting Python-style negative indexing (-1 = last element) and back dating newer methods.
			public ArrayList() {super();}
			public ArrayList(int initialCapacity) {super(initialCapacity);}
			public ArrayList(Collection<? extends E> collection) {super(collection);}
			@SafeVarargs
			public static <E> ArrayList<E> of(E... elements) {return new ArrayList<E>(Arrays.asList(elements));}
			public E lastElement() {return get(size() - 1);}
			@Override
			public E get(int index) {
				if (index < 0) index += size();
				return super.get(index);
			}
		}
	// Public Interface
		/**
		 * Provides access to the current state and context of a pattern match.
		 *
		 * <p>A {@code MatchContext} is supplied to custom functions when they are
		 * invoked during pattern execution. It exposes information about the
		 * input string, current matching position, reading direction, active
		 * flags, calling frame, and current execution depth.
		 *
		 * <p>It also provides access to capture groups encountered during the
		 * match, allowing custom functions to inspect previously captured results.
		 *
		 * <p>The context is associated with a single pattern execution and
		 * reflects the state at the point where a custom function is invoked.
		 */
		public static class MatchContext {
			private int pos;
			private final Map<Object, Expression<?>> subroutines;
			private final Map<Object, Group> captures;
			private final Map<Object, Function<MatchContext, String>> funcs;
			private String string;
			private long stepLimit = 1_000_000L;
			private long timeout = 0L;
			private long depthMax = 1_000L;
			private long steps;
			private long deadline;
			private boolean read;
			private Flags flags;
			private Frame caller;
			private long depth;

			private MatchContext(Map<Object,Expression<?>> subroutines, Map<Object, Group> captures, Map<Object, Function<MatchContext, String>> funcs) {
				this.subroutines = subroutines;
				this.funcs = funcs;
				this.captures = captures;
			}

			// Snapshots call-stack parameters only when invoking user hooks; keeping them as process() args avoids save/restore overhead across lookarounds and groups.
			private void prepareFunction(boolean read, Flags flags, Frame caller, long depth) {
				this.read = read;
				this.flags = flags;
				this.caller = caller;
				this.depth = depth;
			}

			/**
			 * Returns the input string currently being processed.
			 *
			 * @return the input string for the current match attempt
			 */
			public String input() {return string;}
			/**
			 * Returns the current position within the input string.
			 *
			 * @return the current matching position
			 */
			public int position() {return pos;}
			/**
			 * Returns the current reading direction.
			 *
			 * @return {@code true} when reading forward; {@code false} when reading backward
			 */
			public boolean read() {return read;}
			/**
			 * Checks whether the specified pattern flags are enabled in the current context.
			 *
			 * <p>Multiple flags can be checked by supplying them together in the same string.
			 *
			 * @param flags the flag characters to check
			 * @return {@code true} if the specified flags are enabled; {@code false} otherwise
			 */
			public boolean flagged(String flags) {return this.flags.Flagged(flags);}
			/**
			 * Returns the frame that invoked the current custom function.
			 *
			 * @return the calling frame
			 */
			public Frame caller() {return caller;}
			/**
			 * Returns the current pattern execution depth.
			 *
			 * @return the current execution depth
			 */
			public long depth() {return depth;}
			/**
			 * Returns the result of the capture group with the specified numeric index.
			 *
			 * @param name the numeric capture group index
			 * @return the result of the specified capture group
			 */
			public GroupResult group(int name) {return group((Object) name);}
			/**
			 * Returns the result of the capture group with the specified name.
			 *
			 * @param name the capture group name
			 * @return the result of the specified capture group
			 */
			public GroupResult group(String name) {return group((Object) name);}
			private GroupResult group(Object name) {return captures.get(name).groups();}

			// Resets execution counters and sets the absolute nanoTime deadline for the current match attempt.
			private void reset() {
				steps = 0;
				deadline = timeout > 0L ? System.nanoTime() + timeout : 0L;
				this.flags = null;
				this.caller = null;
			}

			// Checks step and timeout limits; uses `& 1023L` to sample System.nanoTime() every 1,024 steps instead of every step.
			// Throws RecExStepLimitExceededException or RecExTimeoutException when exceeded.
			private void tick() { 
				if (stepLimit <= 0L && timeout <= 0L) return;
				steps++;
				if (stepLimit > 0L && steps > stepLimit) throw new RecExStepLimitExceededException();
				if (timeout > 0L && (steps & 1023L) == 0L && System.nanoTime() - deadline > 0L) throw new RecExTimeoutExceededException();
			}

			private void depthCheck(long depth) {
				if (depth > this.depthMax && this.depthMax > 0 ) throw new RecExRecursionDepthExceededException();
			}
		}
		/**
		 * Represents a compiled RecEx expression that can be used to perform
		 * matching operations on input strings.
		 *
		 * <p>A pattern is created by compiling an expression with optional flags.
		 * Once compiled, it can be reused to perform searches, matches, extraction,
		 * splitting, tokenization, and replacement operations.
		 *
		 * <p>Patterns also support custom functions, which can be registered before
		 * the pattern's first execution. Once execution begins, the function
		 * configuration is frozen.
		 *
		 * <p>Execution limits can be configured to restrict the maximum number of
		 * steps, execution time, and recursion depth allowed during a match attempt.
		 */
		public static class Pattern {
			private final Group root;
			private final MatchContext matchContext;
			private PatternCompiler.PatternCompileContext compileContext;
			private boolean functionsFrozen = false;
			private int last;

			// Constructors
				/**
				 * Compiles an expression into a pattern using the default flags.
				 *
				 * <p>The default flags are {@code C} (automatic capturing) and {@code U}
				 * (Unicode mode). All other flags are disabled.
				 *
				 * @param expression the expression to compile
				 * @throws RecExPatternCompilerException if the expression contains invalid syntax
				 *     or references
				 */
				public Pattern(String expression) {this(expression, "");}
				/**
				 * Compiles an expression into a pattern using the specified flags.
				 *
				 * <p>Flags are supplied as a string of flag characters. An uppercase
				 * character enables its corresponding flag, while a lowercase character
				 * disables it. Multiple flags can be combined in the same string. Flags
				 * not specified retain their default state.
				 *
				 * <p>The following flags are available:
				 * <ul>
				 *   <li>{@code I} - Case-insensitive matching.</li>
				 *   <li>{@code M} - Multiline mode.</li>
				 *   <li>{@code S} - Dot-all mode.</li>
				 *   <li>{@code U} - Unicode mode (enabled by default). When disabled, character handling uses ASCII mode.</li>
				 *   <li>{@code X} - Extended mode.</li>
				 *   <li>{@code C} - Automatic capturing (enabled by default).</li>
				 *   <li>{@code L} - Lazy quantifiers by default.</li>
				 *   <li>{@code R} - Automatic execution.</li>
				 * </ul>
				 *
				 * @param expression the expression to compile
				 * @param flags the flags to apply during compilation
				 * @throws RecExPatternCompilerException if the expression contains invalid syntax or references
				 * @throws RecExInvalidFlagException if the flags string contains an unrecognized flag character
				 */
				public Pattern(String expression, String flags) {
					compileContext = new PatternCompiler.PatternCompileContext(expression);
					Flags flg = new Flags((byte) 0b0101000).Masked(flags); // Flags C (Auto capturing) and U (Unicode mode) are on.

					compileContext.captures.put(0, null);
					root = PatternCompiler.compile(compileContext, flg, true, true, true, new Frame(null), null);

					compileContext.captures.put(0, root);
					compileContext.validateSubroutineReferences();
					compileContext.validateCaptureReferences();
					matchContext = compileContext.getMatchContextFrom();
				}
			// Private Implementation
				private MatchResult buildMatchResult() {
					Map<Object, GroupResult> data = matchContext.captures.entrySet()
					.stream()
					.collect(Collectors.toUnmodifiableMap(
					Map.Entry::getKey,
					entry -> entry.getValue().groups())
					);
					return new MatchResult(data);
				}
			// Custom Function Configuration
				/**
				 * Registers a custom function under the specified name.
				 *
				 * <p>The function can be invoked from the expression using its name.
				 * The supplied function receives the current {@link MatchContext} and
				 * returns a string.
				 *
				 * <p>Functions must be registered before the pattern's first match
				 * execution. Once execution begins, the pattern is frozen and no
				 * additional functions can be registered.
				 *
				 * @param name the name used to reference the function in the expression
				 * @param function the function to register
				 * @throws RecExPatternFrozenException if the pattern has already been frozen
				 */
				public void putFunc(String name, Function<MatchContext, String> function) {putFunc((Object) name, function);}
				/**
				 * Registers a custom function under the specified numeric index.
				 *
				 * <p>The function can be invoked from the expression using its index.
				 * The supplied function receives the current {@link MatchContext} and
				 * returns a string.
				 *
				 * <p>Functions must be registered before the pattern's first match
				 * execution. Once execution begins, the pattern is frozen and no
				 * additional functions can be registered.
				 *
				 * @param name the numeric index used to reference the function in the expression
				 * @param function the function to register
				 * @throws RecExPatternFrozenException if the pattern has already been frozen
				 */
				public void putFunc(int name, Function<MatchContext, String> function) {putFunc((Object) name, function);}
				private void putFunc(Object name, Function<MatchContext, String> function) {
					if (functionsFrozen) throw new RecExPatternFrozenException();
					compileContext.putFunc(name, function);
				}
			// Execution Limits
				/**
				 * Sets the maximum number of execution steps allowed during a match attempt.
				 *
				 * <p>A non-positive value disables the step limit.
				 *
				 * @param maxSteps the maximum number of execution steps, or a non-positive
				 *     value to disable the limit
				 * @throws RecExStepLimitExceededException if the execution step limit is exceeded
				 */
				public void setMaxSteps(long maxSteps) {matchContext.stepLimit = maxSteps;};
				/**
				 * Sets the maximum execution time allowed for a match attempt.
				 *
				 * <p>The timeout is specified in nanoseconds. A non-positive value disables
				 * the timeout limit. Timeout checks are performed periodically during
				 * execution, so the actual execution time may exceed the specified limit
				 * slightly.
				 *
				 * @param timeout the maximum execution time in nanoseconds, or a non-positive
				 *     value to disable the limit
				 * @throws RecExTimeoutExceededException if the execution time limit is exceeded
				 */
				public void setTimeout(long timeout) {matchContext.timeout = timeout;};
				/**
				 * Sets the maximum recursion depth allowed during a match attempt.
				 *
				 * <p>A non-positive value disables the recursion depth limit.
				 *
				 * @param maxDepth the maximum recursion depth, or a non-positive value
				 *     to disable the limit
				 * @throws RecExRecursionDepthExceededException if the recursion depth limit
				 *     is exceeded
				 */
				public void setMaxDepth(int maxDepth) {matchContext.depthMax = maxDepth;};
			// Pattern Initialization
				/**
				 * Validates all registered function references and freezes the pattern's
				 * function configuration.
				 *
				 * <p>After this method completes, no additional custom functions can be
				 * registered. Subsequent calls have no effect.
				 *
				 * @throws RecExUnknownFunctionException if the expression references a
				 *     function that has not been registered
				 */
				public void validateFunctionsAndFreeze() {
					if (functionsFrozen) return;
					compileContext.validateFunctionReferences();
					compileContext = null;
					functionsFrozen = true;
				}
			// Internal Types
				/**
				 * Iterates over successive non-overlapping matches of a pattern within
				 * an input string.
				 *
				 * <p>The iterator searches in the configured read direction and produces
				 * each match as a {@link MatchResult}. An optional match limit can restrict
				 * the number of results produced.
				 *
				 * <p>This class implements both {@link Iterator} and {@link Iterable},
				 * allowing it to be used directly in enhanced {@code for} loops.
				 * 
				 * <p>Instances are obtained through the pattern's search methods; the
				 * constructor is not publicly accessible.
				 *
				 * <p>This is a single-pass iterator.
				 * 
				 */
				public static class FindIterator implements Iterator<MatchResult>, Iterable<MatchResult> {
					private final Pattern pat;
					private final String string;
					private final int limit;
					private final boolean read;
					private int count;
					private int start;
					private MatchResult buffer;
					private boolean consumed = true;
					private boolean finished = false;
					private FindIterator(Pattern pat, String string, int start, int limit, boolean read) {
						this.pat = pat;
						this.string = string;
						this.limit = limit;
						this.read = read;
						this.start = start;
					}
					/**
					 * Returns this iterator.
					 *
					 * @return this iterator
					 */
					@Override
					public Iterator<MatchResult> iterator() {return this;}
					/**
					 * Returns whether another match is available.
					 *
					 * @return {@code true} if another match is available; {@code false} otherwise
					 */
					@Override
					public boolean hasNext() {
						if (!consumed) return true;
						if (finished) return false;
						if (count >= limit && limit > 0) return false;
						buffer = pat.find(string, start, read);
						if (buffer == null) {
							finished = true;
							return false;
						} else {
							if (pat.matchContext.pos != pat.last) start = pat.matchContext.pos;
							else if (read ? pat.last == string.length() : pat.last == 0) finished = true;
							else start = pat.last + (read ? Character.charCount(string.codePointAt(pat.last)) : -Character.charCount(string.codePointBefore(pat.last)));

							count++;
							consumed = false;
							return true;
						}
					}
					/**
					 * Returns the next element.
					 *
					 * @return the next element
					 * @throws NoSuchElementException if no more elements are available
					 */
					@Override
					public MatchResult next() {
						if (hasNext()) {consumed = true; return buffer;}
						throw new NoSuchElementException();
					}
				}
				/**
				 * Iterates over successive, potentially overlapping matches of a pattern
				 * within an input string.
				 *
				 * <p>The iterator searches in the configured read direction and produces
				 * each match as a {@link MatchResult}. An optional match limit can restrict
				 * the number of results produced.
				 *
				 * <p>This class implements both {@link Iterator} and {@link Iterable},
				 * allowing it to be used directly in enhanced {@code for} loops.
				 * 
				 * <p>Instances are obtained through the pattern's overlapping search methods;
				 * the constructor is not publicly accessible.
				 *
				 * <p>This is a single-pass iterator.
				 * 
				 */
				public static class OverlappingFindIterator implements Iterator<MatchResult>, Iterable<MatchResult>{
					private final Pattern pat;
					private final String string;
					private final int limit;
					private final boolean read;
					private int count;
					private int start;
					private MatchResult buffer;
					private boolean consumed = true;
					private boolean finished = false;
					private OverlappingFindIterator(Pattern pat, String string, int start, int limit, boolean read) {
						this.pat = pat;
						this.string = string;
						this.limit = limit;
						this.read = read;
						this.start = start;
					}
					/**
					 * Returns this iterator.
					 *
					 * @return this iterator
					 */
					@Override
					public Iterator<MatchResult> iterator() {return this;}
					/**
					 * Returns whether another match is available.
					 *
					 * @return {@code true} if another match is available; {@code false} otherwise
					 */
					@Override
					public boolean hasNext() {
						if (!consumed) return true;
						if (finished) return false;
						if (count >= limit && limit > 0) return false;
						buffer = pat.find(string, start, read);
						if (buffer == null) {
							finished = true;
							return false;
						} else {
							if (read ? pat.last == string.length() : pat.last == 0) finished = true;
							else start = pat.last + (read ? Character.charCount(string.codePointAt(pat.last)) : -Character.charCount(string.codePointBefore(pat.last)));
							count++;
							consumed = false;
							return true;
						}
					}
					/**
					 * Returns the next element.
					 *
					 * @return the next element
					 * @throws NoSuchElementException if no more elements are available
					 */
					@Override
					public MatchResult next() {
						if (hasNext()) {consumed = true; return buffer;}
						throw new NoSuchElementException();
					}
				}
				/**
				 * Iterates over the substrings produced by splitting an input string
				 * at successive matches of a pattern.
				 * 
				 * <p>The iterator searches in the configured read direction and produces
				 * each resulting substring as a {@link String}. An optional limit restricts
				 * the number of splits performed, allowing up to one more substring than
				 * the specified limit to be produced.
				 *
				 * <p>Instances are obtained through the pattern's splitting methods;
				 * the constructor is not publicly accessible.
				 *
				 * <p>This is a single-pass iterator.
				 */
				public static class SplitIterator implements Iterator<String>, Iterable<String>{
					private final Pattern pat;
					private final String string;
					private final int limit;
					private final boolean read;
					private int count;
					private int start;
					private int anchor;
					private String buffer;
					private boolean consumed = true;
					private boolean finished = false;
					private boolean exhausted = false;
					private SplitIterator(Pattern pat, String string, int start, int limit, boolean read) {
						this.pat = pat;
						this.string = string;
						this.limit = limit;
						this.read = read;
						this.start = start;
						this.anchor = read ? 0 : string.length();
					}
					/**
					 * Returns this iterator.
					 *
					 * @return this iterator
					 */
					@Override
					public Iterator<String> iterator() {return this;}
					/**
					 * Returns whether another match is available.
					 *
					 * @return {@code true} if another match is available; {@code false} otherwise
					 */
					@Override
					public boolean hasNext() {
						if (!consumed) return true;
						if (finished) return false;
						if (!exhausted && !(count >= limit && limit > 0) && pat.search(string, start, read)) {
							if (read) buffer = string.substring(anchor, pat.last);
							else buffer = string.substring(pat.last, anchor);
							if (pat.matchContext.pos != pat.last) start = pat.matchContext.pos;
							else if (read ? pat.last == string.length() : pat.last == 0) exhausted = true;
							else start = pat.last + (read ? Character.charCount(string.codePointAt(pat.last)) : -Character.charCount(string.codePointBefore(pat.last)));
							anchor = pat.matchContext.pos;
							consumed = false;
							count++;
							return true;
						} else {
							if (read) buffer = string.substring(anchor, string.length());
							else buffer = string.substring(0, anchor);
							finished = true;
							consumed = false;
							return true;
						}
					}
					/**
					 * Returns the next element.
					 *
					 * @return the next element
					 * @throws NoSuchElementException if no more elements are available
					 */
					@Override
					public String next() {
						if (hasNext()) {consumed = true; return buffer;}
						throw new NoSuchElementException();
					}
				}
				/**
				 * Iterates over the tokens produced by dividing an input string around
				 * successive matches of a pattern.
				 *
				 * <p>The iterator searches in the configured read direction and produces
				 * each token as a {@link Token}. Tokens represent either a substring between
				 * matches or a match itself. An optional match limit can restrict the number
				 * of matches processed.
				 *
				 * <p>Instances are obtained through the pattern's tokenizing methods;
				 * the constructor is not publicly accessible.
				 *
				 * <p>This is a single-pass iterator.
				 */
				public static class TokenIterator implements Iterator<Token>, Iterable<Token>{
					private final FindIterator it; 
					private final String string;
					private final boolean read;
					private int anchor;
					private Token buffer;
					private MatchResult find = null;
					private boolean consumed = true;
					private boolean finished = false;
					private TokenIterator(Pattern pat, String string, int start, int limit, boolean read) {
						this.it = new FindIterator(pat, string, start, limit, read);
						this.string = string;
						this.read = read;
						this.anchor = read ? 0 : string.length();
					}
					/**
					 * Returns this iterator.
					 *
					 * @return this iterator
					 */
					@Override
					public Iterator<Token> iterator() {return this;}
					/**
					 * Returns whether another match is available.
					 *
					 * @return {@code true} if another match is available; {@code false} otherwise
					 */
					@Override
					public boolean hasNext() {
						if (!consumed) return true;
						if (finished) return false;
						if (find == null) {
							if (it.hasNext()) {
								find = it.next();
								// When read = false, find.start() > find.end(), so substring(find.start(), anchor) slices in ascending order and find.end() is the next boundary.
								if (read) buffer = new Token(string.substring(anchor, find.start()));
								else buffer = new Token(string.substring(find.start(), anchor));
								anchor = find.end();
								consumed = false;
								return true;
							} else {
								if (read) buffer = new Token(string.substring(anchor, string.length()));
								else buffer = new Token(string.substring(0, anchor));
								finished = true;
								consumed = false;
								return true;
							}
						} else {
							buffer = new Token(find);
							consumed = false;
							find = null;
							return true;
						}
					}
					/**
					 * Returns the next element.
					 *
					 * @return the next element
					 * @throws NoSuchElementException if no more elements are available
					 */
					@Override
					public Token next() {
						if (hasNext()) {consumed = true; return buffer;}
						throw new NoSuchElementException();
					}
				}
				/**
				 * Represents a segment produced during tokenization, either unmatched text
				 * between pattern matches or a matched portion of the input.
				 *
				 * <p>A token provides access to its text value and, when it represents
				 * a match, the corresponding {@link MatchResult}.
				 *
				 * <p>Instances are produced by the pattern's tokenizing methods; the
				 * constructor is not publicly accessible.
				 */
				public static class Token {
					private final String string;
					private final MatchResult match;
					private Token(MatchResult find) {
						this.string = find.value();
						this.match = find;
					}
					private Token(String string) {
						this.string = string;
						this.match = null;
					}
					/**
					 * Returns the text represented by this token.
					 *
					 * @return the token's text
					 */
					public String value() {return string;}
					/**
					 * Returns whether this token represents a match.
					 *
					 * @return {@code true} if this token represents a match;
					 *     {@code false} otherwise
					 */
					public boolean isMatch() {return match != null;}
					/**
					 * Returns the match associated with this token.
					 *
					 * @return the associated match, or {@code null} if this token
					 *     represents unmatched text
					 */
					public MatchResult match() {return match;}
				}
			// Pattern Matching & Searching
				// lookingAt()
					/**
					 * Attempts to match the pattern at the beginning of the input string,
					 * reading forward.
					 *
					 * @param string the input string to match against
					 * @return {@code true} if the pattern matches at the starting position;
					 *     {@code false} otherwise
					 */
					public boolean lookingAt(String string)						  {return lookingAt(string, 0, true);}
					/**
					 * Attempts to match the pattern at the specified position, reading forward.
					 *
					 * @param string the input string to match against
					 * @param start the position at which matching begins
					 * @return {@code true} if the pattern matches at the specified position;
					 *     {@code false} otherwise
					 */
					public boolean lookingAt(String string, int start)			   {return lookingAt(string, start, true);}
					/**
					 * Attempts to match the pattern at the specified position.
					 *
					 * @param string the input string to match against
					 * @param start the position at which matching begins
					 * @param read {@code true} to read forward; {@code false} to read backward
					 * @return {@code true} if the pattern matches at the specified position;
					 *     {@code false} otherwise
					 */
					public boolean lookingAt(String string, int start, boolean read) {
						validateFunctionsAndFreeze();
						last = start;
						matchContext.pos = start;
						matchContext.string = string;
						root.reset();
						matchContext.subroutines.values().stream().forEach(Expression::reset);
						matchContext.reset();
						return root.process(matchContext, true, read, null, null, 0);
					}
				// matches()
					/**
					 * Attempts to match the entire input string, reading forward.
					 *
					 * @param string the input string to match against
					 * @return {@code true} if the entire input string is matched;
					 *     {@code false} otherwise
					 */
					public boolean matches(String string)			   {return matches(string, true);}
					/**
					 * Attempts to match the entire input string.
					 *
					 * @param string the input string to match against
					 * @param read {@code true} to read forward; {@code false} to read backward
					 * @return {@code true} if the entire input string is matched;
					 *     {@code false} otherwise
					 */
					public boolean matches(String string, boolean read) {
						int target = read ? string.length() : 0;
						if (!lookingAt(string, read ? 0 : string.length(), read)) return false;
						while (matchContext.pos != target)
							if (!root.process(matchContext, false, read, null, null, 0)) return false;
						return true;
					}
				// search()
					/**
					 * Searches the input string for a match, reading forward from the beginning.
					 *
					 * @param string the input string to search
					 * @return {@code true} if a match is found; {@code false} otherwise
					 */
					public boolean search(String string)						  {return search(string, 0, true);}
					/**
					 * Searches the input string for a match, reading forward from the specified
					 * position.
					 *
					 * @param string the input string to search
					 * @param start the position at which searching begins
					 * @return {@code true} if a match is found; {@code false} otherwise
					 */
					public boolean search(String string, int start)			   {return search(string, start, true);}
					/**
					 * Searches the input string for a match, beginning at the specified position.
					 *
					 * @param string the input string to search
					 * @param start the position at which searching begins
					 * @param read {@code true} to search forward; {@code false} to search backward
					 * @return {@code true} if a match is found; {@code false} otherwise
					 */
					public boolean search(String string, int start, boolean read) {
						while (0 <= start && start <= string.length()) {
							boolean success = lookingAt(string, start, read);
							if (success) return true;
							start += read ? 1 : -1;
						}
						return false;
					}
				// match()
					/**
					 * Attempts to match the pattern at the beginning of the input string,
					 * reading forward.
					 *
					 * @param string the input string to match against
					 * @return the match result, or {@code null} if no match is found
					 */
					public MatchResult match(String string)						  {return match(string, 0, true);}
					/**
					 * Attempts to match the pattern at the specified position, reading forward.
					 *
					 * @param string the input string to match against
					 * @param start the position at which matching begins
					 * @return the match result, or {@code null} if no match is found
					 */
					public MatchResult match(String string, int start)			   {return match(string, start, true);}
					/**
					 * Attempts to match the pattern at the specified position.
					 *
					 * @param string the input string to match against
					 * @param start the position at which matching begins
					 * @param read {@code true} to read forward; {@code false} to read backward
					 * @return the match result, or {@code null} if no match is found
					 */
					public MatchResult match(String string, int start, boolean read) {
						return lookingAt(string, start, read) ? buildMatchResult() : null;
					}
				// fullMatch()
					/**
					 * Attempts to match the entire input string, reading forward.
					 *
					 * @param string the input string to match against
					 * @return the match result, or {@code null} if no match is found
					 */
					public MatchResult fullMatch(String string)			   {return fullMatch(string, true);}
					/**
					 * Attempts to match the entire input string.
					 *
					 * @param string the input string to match against
					 * @param read {@code true} to read forward; {@code false} to read backward
					 * @return the match result, or {@code null} if no match is found
					 */
					public MatchResult fullMatch(String string, boolean read) {
						return matches(string, read) ? buildMatchResult() : null;
					}
				// find()
					/**
					 * Searches the input string for a match, reading forward from the beginning.
					 *
					 * @param string the input string to search
					 * @return the first match result, or {@code null} if no match is found
					 */
					public MatchResult find(String string)						  {return find(string, 0, true);}
					/**
					 * Searches the input string for a match, reading forward from the specified
					 * position.
					 *
					 * @param string the input string to search
					 * @param start the position at which searching begins
					 * @return the first match result, or {@code null} if no match is found
					 */
					public MatchResult find(String string, int start)			   {return find(string, start, true);}
					/**
					 * Searches the input string for a match, beginning at the specified position.
					 *
					 * @param string the input string to search
					 * @param start the position at which searching begins
					 * @param read {@code true} to search forward; {@code false} to search backward
					 * @return the first match result, or {@code null} if no match is found
					 */
					public MatchResult find(String string, int start, boolean read) {
						return search(string, start, read) ? buildMatchResult() : null;
					}
				// count()
					/**
					 * Counts the non-overlapping matches in the input string, reading forward
					 * from the beginning.
					 *
					 * @param string the input string to search
					 * @return the number of matches found
					 */
					public int count(String string)						  {return count(string, 0, true);}
					/**
					 * Counts the non-overlapping matches in the input string, reading forward
					 * from the specified position.
					 *
					 * @param string the input string to search
					 * @param start the position at which searching begins
					 * @return the number of matches found
					 */
					public int count(String string, int start)			   {return count(string, start, true);}
					/**
					 * Counts the non-overlapping matches in the input string, beginning at the
					 * specified position.
					 *
					 * @param string the input string to search
					 * @param start the position at which searching begins
					 * @param read {@code true} to search forward; {@code false} to search backward
					 * @return the number of matches found
					 */
					public int count(String string, int start, boolean read) {
						int total = 0;
						while (true) {
							boolean success = search(string, start, read);
							if (!success) return total;
							total++;
							if (matchContext.pos != last) start = matchContext.pos;
							else if (read ? last == string.length() : last == 0) return total;
							else start = last + (read ? Character.charCount(string.codePointAt(last)) : -Character.charCount(string.codePointBefore(last)));
						}
					}
				// countOverlapping()
					/**
					 * Counts the overlapping matches in the input string, reading forward
					 * from the beginning.
					 *
					 * @param string the input string to search
					 * @return the number of matches found
					 */
					public int countOverlapping(String string)						  {return countOverlapping(string, 0, true);}
					/**
					 * Counts the overlapping matches in the input string, reading forward
					 * from the specified position.
					 *
					 * @param string the input string to search
					 * @param start the position at which searching begins
					 * @return the number of matches found
					 */
					public int countOverlapping(String string, int start)			   {return countOverlapping(string, start, true);}
					/**
					 * Counts the overlapping matches in the input string, beginning at the
					 * specified position.
					 *
					 * @param string the input string to search
					 * @param start the position at which searching begins
					 * @param read {@code true} to search forward; {@code false} to search backward
					 * @return the number of matches found
					 */
					public int countOverlapping(String string, int start, boolean read) {
						int total = 0;
						while (true) {
							boolean success = search(string, start, read);
							if (!success) return total;
							total++;
							if (read ? last == string.length() : last == 0) return total;
							else start = last + (read ? Character.charCount(string.codePointAt(last)) : -Character.charCount(string.codePointBefore(last)));
						}
					}
				// before()
					/**
					 * Searches the input string for a match, reading forward from the beginning,
					 * and returns the portion of the string preceding the match.
					 *
					 * @param string the input string to search
					 * @return the portion of the string before the match, or {@code null} if no
					 *     match is found
					 */
					public String before(String string)						  {return before(string, 0, true);}
					/**
					 * Searches the input string for a match, reading forward from the specified
					 * position, and returns the portion of the string preceding the match.
					 *
					 * @param string the input string to search
					 * @param start the position at which searching begins
					 * @return the portion of the string before the match, or {@code null} if no
					 *     match is found
					 */
					public String before(String string, int start)			   {return before(string, start, true);}
					/**
					 * Searches the input string for a match, beginning at the specified position,
					 * and returns the portion of the string preceding the match.
					 *
					 * @param string the input string to search
					 * @param start the position at which searching begins
					 * @param read {@code true} to search forward; {@code false} to search backward
					 * @return the portion of the string before the match, or {@code null} if no
					 *     match is found
					 */
					public String before(String string, int start, boolean read) {
						return search(string, start, read) ? string.substring(0, read ? last : matchContext.pos) : null;
					}
				// after()
					/**
					 * Searches the input string for a match, reading forward from the beginning,
					 * and returns the portion of the string following the match.
					 *
					 * @param string the input string to search
					 * @return the portion of the string after the match, or {@code null} if no
					 *     match is found
					 */
					public String after(String string)						  {return after(string, 0, true);}
					/**
					 * Searches the input string for a match, reading forward from the specified
					 * position, and returns the portion of the string following the match.
					 *
					 * @param string the input string to search
					 * @param start the position at which searching begins
					 * @return the portion of the string after the match, or {@code null} if no
					 *     match is found
					 */
					public String after(String string, int start)			   {return after(string, start, true);}
					/**
					 * Searches the input string for a match, beginning at the specified position,
					 * and returns the portion of the string following the match.
					 *
					 * @param string the input string to search
					 * @param start the position at which searching begins
					 * @param read {@code true} to search forward; {@code false} to search backward
					 * @return the portion of the string after the match, or {@code null} if no
					 *     match is found
					 */
					public String after(String string, int start, boolean read) {
						return search(string, start, read) ? string.substring(read ? matchContext.pos : last, string.length()) : null;
					}
				// findIterator()
					/**
					 * Creates an iterator over matches in the input string, reading forward
					 * from the beginning.
					 *
					 * @param string the input string to search
					 * @return an iterator over the matches found
					 */
					public FindIterator findIterator(String string)									 {return findIterator(string, 0, 0, true);}
					/**
					 * Creates an iterator over matches in the input string, reading forward
					 * from the specified position.
					 *
					 * @param string the input string to search
					 * @param start the position at which searching begins
					 * @return an iterator over the matches found
					 */
					public FindIterator findIterator(String string, int start)						  {return findIterator(string, start, 0, true);}
					/**
					 * Creates an iterator over matches in the input string, reading forward
					 * from the specified position.
					 *
					 * @param string the input string to search
					 * @param start the position at which searching begins
					 * @param limit the maximum number of matches to return, or a non-positive
					 *     value for no limit
					 * @return an iterator over the matches found
					 */
					public FindIterator findIterator(String string, int start, int limit)			   {return findIterator(string, start, limit, true);}
					/**
					 * Creates an iterator over matches in the input string, beginning at the
					 * specified position and reading in the specified direction.
					 *
					 * @param string the input string to search
					 * @param start the position at which searching begins
					 * @param limit the maximum number of matches to return, or a non-positive
					 *     value for no limit
					 * @param read {@code true} to search forward; {@code false} to search backward
					 * @return an iterator over the matches found
					 */
					public FindIterator findIterator(String string, int start, int limit, boolean read) {
						return new FindIterator(this, string, start, limit, read);
					}
				// findAll()
					/**
					 * Finds all non-overlapping matches in the input string, reading forward
					 * from the beginning.
					 *
					 * @param string the input string to search
					 * @return an array containing all matches found, or an empty array if no
					 *     matches are found
					 */
					public MatchResult[] findAll(String string)									 {return findAll(string, 0, 0, true);}
					/**
					 * Finds all non-overlapping matches in the input string, reading forward
					 * from the specified position.
					 *
					 * @param string the input string to search
					 * @param start the position at which searching begins
					 * @return an array containing all matches found, or an empty array if no
					 *     matches are found
					 */
					public MatchResult[] findAll(String string, int start)						  {return findAll(string, start, 0, true);}
					/**
					 * Finds all non-overlapping matches in the input string, reading forward
					 * from the specified position.
					 *
					 * @param string the input string to search
					 * @param start the position at which searching begins
					 * @param limit the maximum number of matches to return, or a non-positive
					 *     value for no limit
					 * @return an array containing the matches found, or an empty array if no
					 *     matches are found
					 */
					public MatchResult[] findAll(String string, int start, int limit)			   {return findAll(string, start, limit, true);}
					/**
					 * Finds all non-overlapping matches in the input string, beginning at the
					 * specified position and reading in the specified direction.
					 *
					 * @param string the input string to search
					 * @param start the position at which searching begins
					 * @param limit the maximum number of matches to return, or a non-positive
					 *     value for no limit
					 * @param read {@code true} to search forward; {@code false} to search backward
					 * @return an array containing the matches found, or an empty array if no
					 *     matches are found
					 */
					public MatchResult[] findAll(String string, int start, int limit, boolean read) {
						List<MatchResult> results = new ArrayList<>();
						findIterator(string, start, limit, read).forEachRemaining(results::add);
						return results.toArray(MatchResult[]::new);
					}
				// overlappingFindIterator()
					/**
					 * Creates an iterator over overlapping matches in the input string, reading
					 * forward from the beginning.
					 *
					 * @param string the input string to search
					 * @return an iterator over the matches found
					 */
					public OverlappingFindIterator overlappingFindIterator(String string)									 {return overlappingFindIterator(string, 0, 0, true);}
					/**
					 * Creates an iterator over overlapping matches in the input string, reading
					 * forward from the specified position.
					 *
					 * @param string the input string to search
					 * @param start the position at which searching begins
					 * @return an iterator over the matches found
					 */
					public OverlappingFindIterator overlappingFindIterator(String string, int start)						  {return overlappingFindIterator(string, start, 0, true);}
					/**
					 * Creates an iterator over overlapping matches in the input string, reading
					 * forward from the specified position.
					 *
					 * @param string the input string to search
					 * @param start the position at which searching begins
					 * @param limit the maximum number of matches to return, or a non-positive
					 *     value for no limit
					 * @return an iterator over the matches found
					 */
					public OverlappingFindIterator overlappingFindIterator(String string, int start, int limit)			   {return overlappingFindIterator(string, start, limit, true);}
					/**
					 * Creates an iterator over overlapping matches in the input string, beginning
					 * at the specified position and reading in the specified direction.
					 *
					 * @param string the input string to search
					 * @param start the position at which searching begins
					 * @param limit the maximum number of matches to return, or a non-positive
					 *     value for no limit
					 * @param read {@code true} to search forward; {@code false} to search backward
					 * @return an iterator over the matches found
					 */
					public OverlappingFindIterator overlappingFindIterator(String string, int start, int limit, boolean read) {
						return new OverlappingFindIterator(this, string, start, limit, read);
					}
				// findAllOverlapping()
					/**
					 * Finds all overlapping matches in the input string, reading forward from
					 * the beginning.
					 *
					 * @param string the input string to search
					 * @return an array containing all matches found, or an empty array if no
					 *     matches are found
					 */
					public MatchResult[] findAllOverlapping(String string)									 {return findAllOverlapping(string, 0, 0, true);}
					/**
					 * Finds all overlapping matches in the input string, reading forward from
					 * the specified position.
					 *
					 * @param string the input string to search
					 * @param start the position at which searching begins
					 * @return an array containing all matches found, or an empty array if no
					 *     matches are found
					 */
					public MatchResult[] findAllOverlapping(String string, int start)						  {return findAllOverlapping(string, start, 0, true);}
					/**
					 * Finds all overlapping matches in the input string, reading forward from
					 * the specified position.
					 *
					 * @param string the input string to search
					 * @param start the position at which searching begins
					 * @param limit the maximum number of matches to return, or a non-positive
					 *     value for no limit
					 * @return an array containing the matches found, or an empty array if no
					 *     matches are found
					 */
					public MatchResult[] findAllOverlapping(String string, int start, int limit)			   {return findAllOverlapping(string, start, limit, true);}
					/**
					 * Finds all overlapping matches in the input string, beginning at the
					 * specified position and reading in the specified direction.
					 *
					 * @param string the input string to search
					 * @param start the position at which searching begins
					 * @param limit the maximum number of matches to return, or a non-positive
					 *     value for no limit
					 * @param read {@code true} to search forward; {@code false} to search backward
					 * @return an array containing the matches found, or an empty array if no
					 *     matches are found
					 */
					public MatchResult[] findAllOverlapping(String string, int start, int limit, boolean read) {
						List<MatchResult> results = new ArrayList<>();
						overlappingFindIterator(string, start, limit, read).forEachRemaining(results::add);
						return results.toArray(MatchResult[]::new);
					}
				// splitIterator()
					/**
					 * Creates an iterator over the substrings produced by splitting the input
					 * string around matches, reading forward from the beginning.
					 *
					 * @param string the input string to split
					 * @return an iterator over the resulting substrings
					 */
					public SplitIterator splitIterator(String string)									 {return splitIterator(string, 0, 0, true);}
					/**
					 * Creates an iterator over the substrings produced by splitting the input
					 * string around matches, reading forward from the specified position.
					 *
					 * @param string the input string to split
					 * @param start the position at which searching begins
					 * @return an iterator over the resulting substrings
					 */
					public SplitIterator splitIterator(String string, int start)						  {return splitIterator(string, start, 0, true);}
					/**
					 * Creates an iterator over the substrings produced by splitting the input
					 * string around matches, reading forward from the specified position.
					 *
					 * @param string the input string to split
					 * @param start the position at which searching begins
					 * @param limit the maximum number of matches to split on, or a non-positive
					 *     value for no limit
					 * @return an iterator over the resulting substrings
					 */
					public SplitIterator splitIterator(String string, int start, int limit)			   {return splitIterator(string, start, limit, true);}
					/**
					 * Creates an iterator over the substrings produced by splitting the input
					 * string around matches, beginning at the specified position and reading
					 * in the specified direction.
					 *
					 * @param string the input string to split
					 * @param start the position at which searching begins
					 * @param limit the maximum number of matches to split on, or a non-positive
					 *     value for no limit
					 * @param read {@code true} to search forward; {@code false} to search backward
					 * @return an iterator over the resulting substrings
					 */
					public SplitIterator splitIterator(String string, int start, int limit, boolean read) {
						return new SplitIterator(this, string, start, limit, read);
					}
				// split()
					/**
					 * Splits the input string around matches, reading forward from the beginning.
					 *
					 * @param string the input string to split
					 * @return an array containing the resulting substrings
					 */
					public String[] split(String string)									 {return split(string, 0, 0, true);}
					/**
					 * Splits the input string around matches, reading forward from the specified
					 * position.
					 *
					 * @param string the input string to split
					 * @param start the position at which searching begins
					 * @return an array containing the resulting substrings
					 */
					public String[] split(String string, int start)						  {return split(string, start, 0, true);}
					/**
					 * Splits the input string around matches, reading forward from the specified
					 * position.
					 *
					 * @param string the input string to split
					 * @param start the position at which searching begins
					 * @param limit the maximum number of matches to split on, or a non-positive
					 *     value for no limit
					 * @return an array containing the resulting substrings
					 */
					public String[] split(String string, int start, int limit)			   {return split(string, start, limit, true);}
					/**
					 * Splits the input string around matches, beginning at the specified position
					 * and reading in the specified direction.
					 *
					 * @param string the input string to split
					 * @param start the position at which searching begins
					 * @param limit the maximum number of matches to split on, or a non-positive
					 *     value for no limit
					 * @param read {@code true} to search forward; {@code false} to search backward
					 * @return an array containing the resulting substrings
					 */
					public String[] split(String string, int start, int limit, boolean read) {
						List<String> results = new ArrayList<>();
						splitIterator(string, start, limit, read).forEachRemaining(results::add);
						return results.toArray(String[]::new);
					}
				// tokenIterator()
					/**
					 * Creates an iterator over the tokens produced by matching against the input
					 * string, reading forward from the beginning.
					 *
					 * @param string the input string to tokenize
					 * @return an iterator over the resulting tokens
					 */
					public TokenIterator tokenIterator(String string)									 {return tokenIterator(string, 0, 0, true);}
					/**
					 * Creates an iterator over the tokens produced by matching against the input
					 * string, reading forward from the specified position.
					 *
					 * @param string the input string to tokenize
					 * @param start the position at which searching begins
					 * @return an iterator over the resulting tokens
					 */
					public TokenIterator tokenIterator(String string, int start)						  {return tokenIterator(string, start, 0, true);}
					/**
					 * Creates an iterator over the tokens produced by matching against the input
					 * string, reading forward from the specified position.
					 *
					 * @param string the input string to tokenize
					 * @param start the position at which searching begins
					 * @param limit the maximum number of matches to include, or a non-positive
					 *     value for no limit
					 * @return an iterator over the resulting tokens
					 */
					public TokenIterator tokenIterator(String string, int start, int limit)			   {return tokenIterator(string, start, limit, true);}
					/**
					 * Creates an iterator over the tokens produced by matching against the input
					 * string, beginning at the specified position and reading in the specified
					 * direction.
					 *
					 * @param string the input string to tokenize
					 * @param start the position at which searching begins
					 * @param limit the maximum number of matches to include, or a non-positive
					 *     value for no limit
					 * @param read {@code true} to search forward; {@code false} to search backward
					 * @return an iterator over the resulting tokens
					 */
					public TokenIterator tokenIterator(String string, int start, int limit, boolean read) {
						return new TokenIterator(this, string, start, limit, read);
					}
				// tokenize()
					/**
					 * Tokenizes the input string by matching against it, reading forward from
					 * the beginning.
					 *
					 * @param string the input string to tokenize
					 * @return an array containing the resulting tokens
					 */
					public Token[] tokenize(String string)									 {return tokenize(string, 0, 0, true);}
					/**
					 * Tokenizes the input string by matching against it, reading forward from
					 * the specified position.
					 *
					 * @param string the input string to tokenize
					 * @param start the position at which searching begins
					 * @return an array containing the resulting tokens
					 */
					public Token[] tokenize(String string, int start)						  {return tokenize(string, start, 0, true);}
					/**
					 * Tokenizes the input string by matching against it, reading forward from
					 * the specified position.
					 *
					 * @param string the input string to tokenize
					 * @param start the position at which searching begins
					 * @param limit the maximum number of matches to include, or a non-positive
					 *     value for no limit
					 * @return an array containing the resulting tokens
					 */
					public Token[] tokenize(String string, int start, int limit)			   {return tokenize(string, start, limit, true);}
					/**
					 * Tokenizes the input string by matching against it, beginning at the
					 * specified position and reading in the specified direction.
					 *
					 * @param string the input string to tokenize
					 * @param start the position at which searching begins
					 * @param limit the maximum number of matches to include, or a non-positive
					 *     value for no limit
					 * @param read {@code true} to search forward; {@code false} to search backward
					 * @return an array containing the resulting tokens
					 */
					public Token[] tokenize(String string, int start, int limit, boolean read) {
						List<Token> results = new ArrayList<>();
						tokenIterator(string, start, limit, read).forEachRemaining(results::add);
						return results.toArray(Token[]::new);
					}
				// replace()
					/**
					 * Replaces all matches in the input string using the specified replacement
					 * function, reading forward from the beginning.
					 *
					 * <p>For each match, the replacement function is called with its
					 * {@link MatchResult}. Portions of the input string that do not match are
					 * preserved.
					 *
					 * @param string the input string to process
					 * @param replacement the function used to generate replacement text for each match
					 * @return the resulting string with all matches replaced
					 */
					public String replace(String string, Function<MatchResult, String> replacement)									 {return replace(string, replacement, 0, 0, true);}
					/**
					 * Replaces matches in the input string using the specified replacement
					 * function, reading forward from the specified position.
					 *
					 * <p>For each match, the replacement function is called with its
					 * {@link MatchResult}. Portions of the input string that do not match are
					 * preserved.
					 *
					 * @param string the input string to process
					 * @param replacement the function used to generate replacement text for each match
					 * @param start the position at which searching begins
					 * @return the resulting string with the matches replaced
					 */
					public String replace(String string, Function<MatchResult, String> replacement, int start)						  {return replace(string, replacement, start, 0, true);}
					/**
					 * Replaces matches in the input string using the specified replacement
					 * function, reading forward from the specified position.
					 *
					 * <p>For each match, the replacement function is called with its
					 * {@link MatchResult}. Portions of the input string that do not match are
					 * preserved.
					 *
					 * @param string the input string to process
					 * @param replacement the function used to generate replacement text for each match
					 * @param start the position at which searching begins
					 * @param limit the maximum number of matches to replace, or a non-positive
					 *     value for no limit
					 * @return the resulting string with the matches replaced
					 */
					public String replace(String string, Function<MatchResult, String> replacement, int start, int limit)			   {return replace(string, replacement, start, limit, true);}
					/**
					 * Replaces matches in the input string using the specified replacement
					 * function, beginning at the specified position and reading in the specified
					 * direction.
					 *
					 * <p>For each match, the replacement function is called with its
					 * {@link MatchResult}. Portions of the input string that do not match are
					 * preserved.
					 *
					 * @param string the input string to process
					 * @param replacement the function used to generate replacement text for each match
					 * @param start the position at which searching begins
					 * @param limit the maximum number of matches to replace, or a non-positive
					 *     value for no limit
					 * @param read {@code true} to search forward; {@code false} to search backward
					 * @return the resulting string with the matches replaced
					 */
					public String replace(String string, Function<MatchResult, String> replacement, int start, int limit, boolean read) {
						StringBuilder result = new StringBuilder();
						for (Token token : tokenIterator(string, start, limit, read)) {
							if (token.isMatch()) {
								result.append(replacement.apply(token.match()));
							} else {
								result.append(token.value());
							}
						}
						return result.toString();
					}
					/**
					 * Replaces all matches in the input string using the specified replacement.
					 *
					 * <p>The replacement is applied to each match, and portions of the input
					 * string that do not match are preserved.
					 *
					 * @param string the input string to process
					 * @param replacement the compiled replacement to apply to each match
					 * @return the resulting string with all matches replaced
					 * @throws RecExUnknownCaptureGroupException if the replacement references
					 *     a capture group that does not exist in this pattern
					 */
					public String replace(String string, Replacement replacement)                                     {return replace(string, replacement.validateCaptureReferences(this)::format);}
					/**
					 * Replaces matches in the input string using the specified replacement,
					 * reading forward from the specified position.
					 *
					 * <p>The replacement is applied to each match, and portions of the input
					 * string that do not match are preserved.
					 *
					 * @param string the input string to process
					 * @param replacement the compiled replacement to apply to each match
					 * @param start the position at which searching begins
					 * @return the resulting string with the matches replaced
					 * @throws RecExUnknownCaptureGroupException if the replacement references
					 *     a capture group that does not exist in this pattern
					 */
					public String replace(String string, Replacement replacement, int start)                          {return replace(string, replacement.validateCaptureReferences(this)::format, start);}
					/**
					 * Replaces matches in the input string using the specified replacement,
					 * reading forward from the specified position.
					 *
					 * <p>The replacement is applied to each match, and portions of the input
					 * string that do not match are preserved.
					 *
					 * @param string the input string to process
					 * @param replacement the compiled replacement to apply to each match
					 * @param start the position at which searching begins
					 * @param limit the maximum number of matches to replace, or a non-positive
					 *     value for no limit
					 * @return the resulting string with the matches replaced
					 * @throws RecExUnknownCaptureGroupException if the replacement references
					 *     a capture group that does not exist in this pattern
					 */
					public String replace(String string, Replacement replacement, int start, int limit)               {return replace(string, replacement.validateCaptureReferences(this)::format, start, limit);}
					/**
					 * Replaces matches in the input string using the specified replacement,
					 * beginning at the specified position and reading in the specified
					 * direction.
					 *
					 * <p>The replacement is applied to each match, and portions of the input
					 * string that do not match are preserved.
					 *
					 * @param string the input string to process
					 * @param replacement the compiled replacement to apply to each match
					 * @param start the position at which searching begins
					 * @param limit the maximum number of matches to replace, or a non-positive
					 *     value for no limit
					 * @param read {@code true} to search forward; {@code false} to search backward
					 * @return the resulting string with the matches replaced
					 * @throws RecExUnknownCaptureGroupException if the replacement references
					 *     a capture group that does not exist in this pattern
					 */
					public String replace(String string, Replacement replacement, int start, int limit, boolean read) {return replace(string, replacement.validateCaptureReferences(this)::format, start, limit, read);}
					/**
					 * Replaces matches in the input string using the specified replacement
					 * expression, reading forward from the beginning.
					 *
					 * <p>The replacement expression is compiled into a {@link Replacement}
					 * before being applied. Portions of the input string that do not match
					 * are preserved.
					 *
					 * @param string the input string to process
					 * @param replacement the replacement expression to apply to each match
					 * @return the resulting string with the matches replaced
					 * @throws RecExReplacementCompilerException if the replacement expression
					 *     contains invalid syntax
					 * @throws RecExUnknownCaptureGroupException if the replacement expression
					 *     references a capture group that does not exist in this pattern
					 */
					public String replace(String string, String replacement)                                          {return replace(string, new Replacement(replacement));}
					/**
					 * Replaces matches in the input string using the specified replacement
					 * expression, reading forward from the specified position.
					 *
					 * <p>The replacement expression is compiled into a {@link Replacement}
					 * before being applied. Portions of the input string that do not match
					 * are preserved.
					 *
					 * @param string the input string to process
					 * @param replacement the replacement expression to apply to each match
					 * @param start the position at which searching begins
					 * @return the resulting string with the matches replaced
					 * @throws RecExReplacementCompilerException if the replacement expression
					 *     contains invalid syntax
					 * @throws RecExUnknownCaptureGroupException if the replacement expression
					 *     references a capture group that does not exist in this pattern
					 */
					public String replace(String string, String replacement, int start)                               {return replace(string, new Replacement(replacement), start);}
					/**
					 * Replaces matches in the input string using the specified replacement
					 * expression, reading forward from the specified position.
					 *
					 * <p>The replacement expression is compiled into a {@link Replacement}
					 * before being applied. Portions of the input string that do not match
					 * are preserved.
					 *
					 * @param string the input string to process
					 * @param replacement the replacement expression to apply to each match
					 * @param start the position at which searching begins
					 * @param limit the maximum number of matches to replace, or a non-positive
					 *     value for no limit
					 * @return the resulting string with the matches replaced
					 * @throws RecExReplacementCompilerException if the replacement expression
					 *     contains invalid syntax
					 * @throws RecExUnknownCaptureGroupException if the replacement expression
					 *     references a capture group that does not exist in this pattern
					 */
					public String replace(String string, String replacement, int start, int limit)                    {return replace(string, new Replacement(replacement), start, limit);}
					/**
					 * Replaces matches in the input string using the specified replacement
					 * expression, beginning at the specified position and reading in the
					 * specified direction.
					 *
					 * <p>The replacement expression is compiled into a {@link Replacement}
					 * before being applied. Portions of the input string that do not match
					 * are preserved.
					 *
					 * @param string the input string to process
					 * @param replacement the replacement expression to apply to each match
					 * @param start the position at which searching begins
					 * @param limit the maximum number of matches to replace, or a non-positive
					 *     value for no limit
					 * @param read {@code true} to search forward; {@code false} to search backward
					 * @return the resulting string with the matches replaced
					 * @throws RecExReplacementCompilerException if the replacement expression
					 *     contains invalid syntax
					 * @throws RecExUnknownCaptureGroupException if the replacement expression
					 *     references a capture group that does not exist in this pattern
					 */
					public String replace(String string, String replacement, int start, int limit, boolean read)      {return replace(string, new Replacement(replacement), start, limit, read);}
		}
		/**
		 * Represents a compiled replacement expression that can be used to generate
		 * replacement text from match results.
		 *
		 * <p>A replacement expression is compiled when a {@code Replacement} object
		 * is constructed. The resulting object can then be reused to format multiple
		 * match results without recompiling the expression.
		 *
		 * <p>Capture group references are validated against the pattern when the
		 * replacement is used. A replacement can therefore be compiled independently
		 * of the pattern it will eventually be used with.
		 */
		public static class Replacement {
			private final ReplacementGroup root;
			private final Map<Object, RecExUnknownCaptureGroupException> captures_referenced;
			private Pattern lastValidated = null;

			// Replacement Construction
				/**
				 * Compiles a replacement expression into a reusable {@code Replacement}.
				 *
				 * <p>Capture group references are recorded during compilation and validated
				 * against a pattern when the replacement is applied.
				 *
				 * @param expression the replacement expression to compile
				 * @throws RecExReplacementCompilerException if the expression contains invalid syntax
				 */
				public Replacement(String expression) {
					ReplacementCompiler.ReplacementCompileContext context = new ReplacementCompiler.ReplacementCompileContext(expression);
					this.root = ReplacementCompiler.compile(context, true);
					this.captures_referenced = context.captures_referenced;
				}
			// Capture Reference Validation
				private Replacement validateCaptureReferences(Pattern pattern) {
					if (pattern == lastValidated || captures_referenced.isEmpty()) return this;
					for (Map.Entry<Object, RecExUnknownCaptureGroupException> entry : captures_referenced.entrySet()) {
						if (!pattern.matchContext.captures.containsKey(entry.getKey())) throw entry.getValue();
					}
					lastValidated = pattern;
					return this;
				}
			// Replacement Formatting
				/**
				 * Formats the specified match result using this replacement expression.
				 *
				 * <p>The match result is used to resolve capture group references and
				 * generate the resulting replacement string. This method can be used
				 * independently of pattern matching, provided a suitable {@link MatchResult}
				 * is available.
				 *
				 * @param result the match result to format
				 * @return the formatted replacement string
				 */
				public String format(MatchResult result) {
					return root.process(result);
				}
		}
		/**
		 * Represents the result of a pattern match, providing access to the
		 * capture groups and their captured values.
		 *
		 * <p>A {@code MatchResult} contains the capture data produced by a match
		 * and can be used independently of the pattern that produced it.
		 */
		public static class MatchResult {
			private final Map<Object, GroupResult> results;

			private MatchResult(Map<Object, GroupResult> results) {this.results = results;}


			/**
			 * Retrieves the capture group with the specified name.
			 *
			 * @param name the name of the capture group
			 * @return the {@link GroupResult} associated with the specified group
			 * @throws RecExUnknownGroupException if no capture group with the specified name exists
			 */
			public GroupResult group(String name) {return group((Object) name);}
			/**
			 * Retrieves the capture group with the specified index.
			 *
			 * @param name the index of the capture group, where {@code 0} represents the entire match
			 * @return the {@link GroupResult} associated with the specified group
			 * @throws RecExUnknownGroupException if no capture group with the specified index exists
			 */
			public GroupResult group(int name) {return group((Object) name);}
			private GroupResult group(Object name) {
				GroupResult result = results.get(name);
				if (result == null) throw new RecExUnknownGroupException(name);
				return result;
			}

			/**
			 * Returns the full matched substring.
			 *
			 * @return the text matched by the pattern
			 */
			public String value() {return results.get(0).capture(0).value();}
			/**
			 * Returns the index at which the match began.
			 *
			 * @return the starting index of the match
			 */
			public int start() {return results.get(0).capture(0).start();}
			/**
			 * Returns the index at which the match ended.
			 *
			 * @return the ending index of the match
			 */
			public int end() {return results.get(0).capture(0).end();}
			/**
			 * Returns the leftmost index of the match.
			 *
			 * @return the leftmost index of the match
			 */
			public int left() {return results.get(0).capture(0).left();}
			/**
			 * Returns the rightmost index of the match.
			 *
			 * @return the rightmost index of the match
			 */
			public int right() {return results.get(0).capture(0).right();}
			/**
			 * Returns the span occupied by the match.
			 *
			 * @return the {@link Span} of the match
			 */
			public Span span() {return results.get(0).capture(0).span();}
			/**
			 * Returns the root frame associated with the match.
			 *
			 * @return the {@link Frame} in which the match originated
			 */
			public Frame rootFrame() {return results.get(0).capture(0).frame();}

		}
		/**
		 * Represents the collection of captures produced by a capture group
		 * during a pattern match.
		 *
		 * <p>A {@code GroupResult} provides access to individual captures and
		 * supports filtering them by their calling frame or captured span.
		 */
		public static class GroupResult {
			private final Capture[] captures;

			private GroupResult(Capture[] captures) {this.captures = captures;}
			private GroupResult(ArrayList<Capture> captures) {this.captures = captures.toArray(Capture[]::new);}

			/**
			 * Returns a group result containing only captures associated with the
			 * specified frame.
			 *
			 * @param frame the frame used to filter the captures
			 * @return a {@code GroupResult} containing captures associated with the specified frame
			 */
			public GroupResult inFrame(Frame frame) {return new GroupResult(Arrays.stream(captures).filter(capture -> capture.wasCalledBy(frame)).toArray(Capture[]::new));}
			/**
			 * Returns a group result containing only captured captures whose spans
			 * are fully contained within the specified span.
			 *
			 * <p>Captures that were not captured are excluded from the result.
			 *
			 * @param span the span used to filter the captures
			 * @return a {@link CapturedGroupResult} containing the matching captures
			 */
			public CapturedGroupResult inSpan(Span span) {return new CapturedGroupResult(Arrays.stream(captures).filter(capture -> capture.isCaptured() && span.contains(capture.span())).toArray(CaptureResult[]::new));}
			/**
			 * Returns a group result containing only captures that were successfully
			 * captured.
			 *
			 * <p>Captures that were not captured are excluded from the result.
			 *
			 * @return a {@link CapturedGroupResult} containing only captured entries
			 */
			public CapturedGroupResult captured() {return new CapturedGroupResult(Arrays.stream(captures).filter(Capture::isCaptured).toArray(CaptureResult[]::new));}

			/**
			 * Returns an array containing all captures in this group result.
			 *
			 * <p>The returned array is a copy; modifying it does not affect this
			 * group result.
			 *
			 * @return an array containing all captures
			 */
			public Capture[] captures() {return captures.clone();}
			/**
			 * Returns an array containing the values of all captures in this group result.
			 *
			 * <p>Entries may be {@code null} when the corresponding capture has no
			 * captured value.
			 *
			 * @return an array containing the capture values
			 */
			public String[] values() {return Arrays.stream(captures).map(Capture::value).toArray(String[]::new);}
			/**
			 * Returns the value of the last capture in this group result.
			 *
			 * @return the value of the last capture, or {@code null} if it has no captured value
			 * @throws IndexOutOfBoundsException if this group result contains no captures
			 */
			public String value() {return value(-1);}
			/**
			 * Returns the value of the capture at the specified index.
			 *
			 * <p>Negative indices count backward from the end of the capture array,
			 * with {@code -1} referring to the last capture.
			 *
			 * @param index the index of the capture
			 * @return the capture value, or {@code null} if the capture has no captured value
			 * @throws IndexOutOfBoundsException if the index is out of bounds
			 */
			public String value(int index) {return capture(index).value();}
			/**
			 * Returns the span of the last capture in this group result.
			 *
			 * @return the span of the last capture, or {@code null} if it has no captured span
			 * @throws IndexOutOfBoundsException if this group result contains no captures
			 */
			public Span span() {return span(-1);}
			/**
			 * Returns the span of the capture at the specified index.
			 *
			 * <p>Negative indices count backward from the end of the capture array,
			 * with {@code -1} referring to the last capture.
			 *
			 * @param index the index of the capture
			 * @return the capture span, or {@code null} if the capture has no captured span
			 * @throws IndexOutOfBoundsException if the index is out of bounds
			 */
			public Span span(int index) {return capture(index).span();}
			/**
			 * Returns the last capture in this group result.
			 *
			 * @return the last capture
			 * @throws IndexOutOfBoundsException if this group result contains no captures
			 */
			public Capture capture() {return capture(-1);}
			/**
			 * Returns the capture at the specified index.
			 *
			 * <p>Negative indices count backward from the end of the capture array,
			 * with {@code -1} referring to the last capture.
			 *
			 * @param index the index of the capture
			 * @return the capture at the specified index
			 * @throws IndexOutOfBoundsException if the index is out of bounds
			 */
			public Capture capture(int index) {
				if (index < 0) index += captures.length;
				if (index < 0 || index >= captures.length) return new MissingCapture(null, null);
				return captures[index];
			}

			private boolean inBounds(int index) {
				if (index < 0) index += captures.length;
				return 0 <= index && index < captures.length;
			}
		}
		/**
		 * Represents a group result containing only successfully captured results.
		 *
		 * <p>A {@code CapturedGroupResult} extends {@link GroupResult} while
		 * providing access to captures as {@link CaptureResult} instances.
		 */
		public static class CapturedGroupResult extends GroupResult {
		    private CapturedGroupResult(Capture[] captures) {super(captures);}
		    private CapturedGroupResult(ArrayList<Capture> captures) {super(captures);}

		    /**
		     * Returns a captured group result containing only captures associated
		     * with the specified frame.
		     *
		     * @param frame the frame used to filter the captures
		     * @return a {@code CapturedGroupResult} containing captures associated with the specified frame
		     */
		    @Override
		    public CapturedGroupResult inFrame(Frame frame) {
		        return new CapturedGroupResult(Arrays.stream(captures())
		            .filter(capture -> capture.wasCalledBy(frame))
		            .toArray(CaptureResult[]::new));
		    }
		    /**
		     * Returns a captured group result containing only captures whose spans
		     * are fully contained within the specified span.
		     *
		     * @param span the span used to filter the captures
		     * @return a {@code CapturedGroupResult} containing the matching captures
		     */
		    @Override
		    public CapturedGroupResult inSpan(Span span) {
		        return new CapturedGroupResult(Arrays.stream(captures())
		            .filter(capture -> span.contains(capture.span()))
		            .toArray(CaptureResult[]::new));
		    }
		    /**
		     * Returns an array containing all captures in this group result.
		     *
		     * <p>The returned array is a copy; modifying it does not affect this
		     * group result.
		     *
		     * @return an array containing all captured results
		     */
		    @Override
		    public CaptureResult[] captures() {
		        return (CaptureResult[]) super.captures();
		    }
		    /**
		     * Returns an array containing the values of all captures in this group result.
		     *
		     * <p>Unlike {@link GroupResult#values()}, no entries in the returned
		     * array are {@code null}.
		     *
		     * @return an array containing all captured values
		     */
		    @Override
		    public String[] values() {
		        return super.values();
		    }
		    /**
		     * Returns the value of the last capture in this group result.
		     *
		     * @return the value of the last captured result
		     */
		    @Override
		    public String value() {
		        return super.value();
		    }
		    /**
		     * Returns the value of the capture at the specified index.
		     *
		     * <p>Negative indices count backward from the end of the capture array,
		     * with {@code -1} referring to the last capture.
		     *
		     * @param index the index of the capture
		     * @return the value of the specified captured result
		     */
		    @Override
		    public String value(int index) {
		        return super.value(index);
		    }
		    /**
		     * Returns the span of the last capture in this group result.
		     *
		     * @return the span of the last captured result
		     */
		    @Override
		    public Span span() {
		        return super.span();
		    }
		    /**
		     * Returns the span of the capture at the specified index.
		     *
		     * <p>Negative indices count backward from the end of the capture array,
		     * with {@code -1} referring to the last capture.
		     *
		     * @param index the index of the capture
		     * @return the span of the specified captured result
		     */
		    @Override
		    public Span span(int index) {
		        return super.span(index);
		    }
		    /**
		     * Returns the last capture in this group result.
		     *
		     * @return the last captured result
		     */
		    @Override
		    public CaptureResult capture() {
		        return (CaptureResult) super.capture();
		    }
		    /**
		     * Returns the capture at the specified index.
		     *
		     * <p>Negative indices count backward from the end of the capture array,
		     * with {@code -1} referring to the last capture.
		     *
		     * @param index the index of the capture
		     * @return the captured result at the specified index
		     */
		    @Override
		    public CaptureResult capture(int index) {
		        return (CaptureResult) super.capture(index);
		    }
		}
		/**
		 * Represents a capture group result within a pattern match.
		 *
		 * <p>A capture records its associated frame and caller, along with
		 * information describing whether the capture was successfully completed.
		 *
		 * <p>Concrete capture types represent the different states a capture
		 * can be in, such as a successfully captured result, an open capture,
		 * or a capture that was never encountered.
		 */
		public static abstract class Capture {
			// `thisFrame` is the lexical/recursive frame owned by this group (if `^` was set);
			// `thisCaller` is the frame active when the group was entered (used by inFrame() and &^ backreferences).
			private final Frame thisFrame;
			private final Frame thisCaller;

			protected Capture(Frame thisFrame, Frame thisCaller) {
				this.thisFrame = thisFrame;
				this.thisCaller = thisCaller;
			}

			// `start` and `end` reflect match direction (start > end when read = false);
			// `left()` and `right()` normalize them to ascending string indices for Span/substring slicing.
			/**
			 * Returns whether this capture was called by the specified frame.
			 *
			 * @param frame the frame to check against
			 * @return {@code true} if this capture was called by the specified frame
			 */
			public boolean wasCalledBy(Frame frame) {return this.thisCaller.equals(frame);}
			/**
			 * Returns the frame associated with this capture.
			 *
			 * @return the {@link Frame} owned by the capture group
			 */
			public Frame frame() {return thisFrame;}
			/**
			 * Returns the frame that called the capture group.
			 *
			 * @return the calling {@link Frame}
			 */
			public Frame caller() {return thisCaller;}
			/**
			 * Returns whether this capture was successfully completed.
			 *
			 * @return {@code true} if this capture represents a successfully completed capture
			 */
			public boolean isCaptured() {return false;}
			/**
			 * Returns whether this capture is still open.
			 *
			 * @return {@code true} if this capture has been opened but not yet completed
			 */
			public boolean isOpen() {return false;}
			/**
			 * Returns whether this capture was never encountered.
			 *
			 * @return {@code true} if this capture was never encountered during matching
			 */
			public boolean isMissing() {return false;}
			/**
			 * Returns the substring captured by this capture.
			 *
			 * @return the captured substring, or {@code null} if no value was captured
			 */
			public String value() {return null;}
			/**
			 * Returns the span occupied by this capture.
			 *
			 * @return the {@link Span} occupied by this capture, or {@code null} if the capture was not completed
			 */
			public Span span() {return null;}
			/**
			 * Returns the starting index of this capture, relative to the direction of matching.
			 *
			 * @return the starting index, or {@code null} if the capture was never encountered
			 */
			public Integer start() {return null;}
			/**
			 * Returns the ending index of this capture, relative to the direction of matching.
			 *
			 * @return the ending index, or {@code null} if the capture was not completed
			 */
			public Integer end() {return null;}
			/**
			 * Returns the leftmost index occupied by this capture.
			 *
			 * @return the leftmost index, or {@code null} if the capture was not completed
			 */
			public Integer left() {return null;}
			/**
			 * Returns the rightmost index occupied by this capture.
			 *
			 * @return the rightmost index, or {@code null} if the capture was not completed
			 */
			public Integer right() {return null;}
		}
		/**
		 * Represents a successfully completed capture within a pattern match.
		 *
		 * <p>A {@code CaptureResult} contains the substring captured by a group,
		 * together with the starting and ending indices of that capture.
		 *
		 * <p>Unlike other {@link Capture} types, a {@code CaptureResult} is always
		 * successfully completed and provides access to its captured value and
		 * positional information.
		 *
		 * <p>The starting and ending indices reflect the direction of matching,
		 * while the leftmost and rightmost indices are normalized to ascending
		 * string positions and are used to define the capture's {@link Span}.
		 */
		public static class CaptureResult extends Capture {
			private final String match;
			private final int start;
			private final int end;

			private CaptureResult(String match, int start, int end, Frame thisFrame, Frame thisCaller) {
				super(thisFrame, thisCaller);
				this.match = match;
				this.start = start;
				this.end = end;
			}

			/**
			 * Returns {@code true}, as this capture was successfully completed.
			 *
			 * @return {@code true}
			 */
			@Override
			public boolean isCaptured() {return true;}
			@Override
			public String value() {return match;}
			@Override
			public Span span() {return new Span(left(), right());}
			@Override
			public Integer start() {return start;}
			@Override
			public Integer end() {return end;}
			@Override
			public Integer left() {return Math.min(start, end);}
			@Override
			public Integer right() {return Math.max(start, end);}
		}
		/**
		 * Represents a capture that has been opened but not yet completed.
		 *
		 * <p>An {@code OpenCapture} records the starting index of a capture
		 * whose matching expression has begun but has not yet finished.
		 *
		 * <p>Unlike a completed {@link CaptureResult}, an {@code OpenCapture}
		 * does not yet have a captured value or ending index.
		 */
		public static class OpenCapture extends Capture {
			private final int start;
			public OpenCapture(int start, Frame thisFrame, Frame thisCaller) {
				super(thisFrame, thisCaller);
				this.start = start;
			}
			/**
			 * Returns {@code true}, as this capture has been opened but not yet completed.
			 *
			 * @return {@code true}
			 */
			@Override
			public boolean isOpen() {return true;}
			@Override
			public Integer start() {return start;}
		}
		/**
		 * Represents a capture group that was never encountered during a pattern match.
		 *
		 * <p>A {@code MissingCapture} indicates that the capture group was not
		 * reached during matching and therefore has no captured value or
		 * positional information.
		 */
		public static class MissingCapture extends Capture {
			public MissingCapture(Frame thisFrame, Frame thisCaller) {super(thisFrame, thisCaller);}
			/**
			 * Returns {@code true}, as this capture was never encountered during matching.
			 *
			 * @return {@code true}
			 */
			@Override
			public boolean isMissing() {return true;}
		}
		/**
		 * Represents a frame within the pattern matching execution.
		 *
		 * <p>Frames form a parent-child hierarchy, allowing captures to be
		 * associated with the frame in which they were created and related
		 * to their calling frames.
		 */
		public static class Frame {
			private final Frame parent;

			private Frame(Frame parent) {
				this.parent = parent;
			}
			/**
			 * Returns the ancestor frame at the specified number of levels above this frame.
			 *
			 * <p>An index of {@code 0} returns this frame, {@code 1} returns its
			 * parent, and higher values continue traversing the parent hierarchy.
			 *
			 * @param i the number of levels to traverse
			 * @return the frame at the specified level, or {@code null} if no such ancestor exists
			 */
			public Frame getParent(int i) {
				if (i == 0) return this;
				if (parent == null) return null;
				return parent.getParent(i - 1);
			}
		}
		/**
		 * Represents a range of character positions within a string.
		 *
		 * <p>A {@code Span} is defined by its starting and ending indices,
		 * with the ending index exclusive.
		 */
		public static record Span(int start, int end) {
			/**
			 * Returns the length of this span.
			 *
			 * @return the difference between the ending and starting indices
			 */
			public int length() {return end - start;}
			/**
			 * Returns whether this span completely contains the specified span.
			 *
			 * @param span the span to check
			 * @return {@code true} if the specified span is entirely contained within this span
			 */
			public boolean contains(Span span) {return this.start <= span.start && this.end >= span.end;}
			/**
			 * Returns whether this span overlaps the specified span.
			 *
			 * <p>Two spans overlap if they share at least one character position.
			 * Merely touching at an endpoint does not count as overlapping.
			 *
			 * @param span the span to check
			 * @return {@code true} if the spans overlap
			 */
			public boolean overlaps(Span span) {return this.start < span.end && this.end > span.start;}
		}
	// Expressions
		private static interface Expression<T extends Expression<T>> {
			boolean process(MatchContext context, boolean dir, boolean read, Flags flags, Frame caller, long depth);
			@SuppressWarnings("unchecked")
			default T copy(Frame caller) {return (T) this;}
			default void delete() {}
			default void reset() {}
		}
		private static interface ZeroWidth<T extends ZeroWidth<T>> extends Expression<T> {}
		private static interface Quantifier<T extends Quantifier<T>> extends Expression<T> {}
		private static interface Fuzzy<T extends Fuzzy<T>> extends Expression<T> {}
		private static class Group implements Expression<Group> {
			private final ArrayList<Expression<?>> exps;
			private final Flags flg;
			private final boolean isCapturing;
			private final boolean isFrame;
			private final boolean isRoot;
			private final boolean isStatic;
			private final Frame thisFrame;
			private final Frame thisCaller;
			private boolean isParent = false;
			private boolean isCopy = false;
			private Integer start;
			private Integer end;
			private String match;
			private ArrayList<Group> copies = null;

			private Group(ArrayList<Expression<?>> exps, Flags flg, boolean isCapturing, boolean isFrame, boolean isRoot, boolean isStatic, Frame thisFrame, Frame thisCaller) {
				this.exps = exps;
				this.flg = flg;
				this.isCapturing = isCapturing;
				this.isFrame = isFrame;
				this.isRoot = isRoot;
				this.isStatic = isStatic;
				this.thisCaller = thisCaller;
				this.thisFrame = thisFrame;
			}

			@Override
			public boolean process(MatchContext context, boolean dir, boolean read, Flags flags, Frame caller, long depth) {
				int i;

				if (exps.isEmpty()) {
					if (dir) {
						start = context.pos;
						end = context.pos;
						match = "";
						return true;
					} else {
						start = null;
						end = null;
						match = null;
						return false;
					}
				}

				if (dir) {
					i = 0;
					start = context.pos;
				} else {
					i = exps.size() - 1;
				}

				while (true) {
					context.tick();
					dir = exps.get(read ? i : exps.size() - i - 1).process(context, dir, read, flg, thisFrame, depth);

					i += dir ? 1 : -1;

					if (i >= exps.size()) {
						end = context.pos;
						match = context.string.substring(Math.min(start, end), Math.max(start, end));
						return true;
					}
					if (i < 0) {
						start = null;
						end = null;
						match = null;
						return false;
					}
				}
			}

			@Override
			public Group copy(Frame caller) {
				if (isStatic) return this;

				isParent = !isCopy;
				if (copies == null) copies = new ArrayList<>();
				// Spawns a sibling frame under the same parent (`thisFrame.getParent(1)`) so quantified copies stay peers rather than nesting.
				Frame thisNewFrame = isFrame ? new Frame(caller) : caller;
				Group new_group = new Group(exps.stream().map(item -> item.copy(thisNewFrame)).collect(Collectors.toCollection(ArrayList::new)), flg, isCapturing, isFrame, false, false, thisNewFrame, caller);
				new_group.beCopy(copies);
				if (isCapturing) copies.add(new_group);
				return new_group;
			}

			public void beCopy(ArrayList<Group> copies) {
				this.copies = copies;
				isCopy = true;
			}

			@Override
			public void delete() {
				if (isStatic) return;
				if (isCopy) copies.remove(this);
				exps.forEach(Expression::delete);
				start = null;
				end = null;
				match = null;
			}

			@Override
			public void reset() {
				copies = null;
				isParent = false;
				isCopy = false;
				start = null;
				end = null;
				match = null;
				exps.stream().forEach(Expression::reset);
			}

			public GroupResult groups() {
				if (isParent) {
					ArrayList<Capture> result = new ArrayList<>();
					if (isRoot) result.add(group());
					for (Group copy : copies) result.add(copy.group());
					return new GroupResult(result);
				}
				return new GroupResult(ArrayList.of(group()));
			}

			public Capture group() {
				if (start == null) return new MissingCapture(thisFrame, thisCaller);
				if (end == null) return new OpenCapture(start, thisFrame, thisCaller);
				return new CaptureResult(match, start, end, thisFrame, thisCaller);
			}
		}
		private static class AtomicGroup implements Expression<AtomicGroup> {
			private final Expression<?> exp;
			private int store;
			public AtomicGroup(Expression<?> exp) {this.exp = exp;}

			@Override
			public boolean process(MatchContext context, boolean dir, boolean read, Flags flags, Frame caller, long depth) {
				if (dir) store = context.pos;
				else {context.pos = store; exp.delete(); return false;}
				dir = exp.process(context, true, read, flags, caller, depth);
				return dir;
			}

			@Override
			public AtomicGroup copy(Frame caller) {return new AtomicGroup(exp.copy(caller));}

			@Override
			public void delete() {exp.delete();}

			@Override
			public void reset() {exp.reset();}
		}
		private static class Lookahead implements ZeroWidth<Lookahead> {
			private final Group exp;

			public Lookahead(Group exp) {this.exp = exp;}

			@Override
			public boolean process(MatchContext context, boolean dir, boolean read, Flags flags, Frame caller, long depth) {
				if (!dir) {exp.delete(); return false;}
				int store = context.pos;
				dir = exp.process(context, dir, true, flags, caller, depth);
				context.pos = store;
				return dir;
			}

			@Override
			public Lookahead copy(Frame caller) {return exp.isStatic ? this : new Lookahead(exp.copy(caller));}

			@Override
			public void delete() {exp.delete();}

			@Override
			public void reset() {exp.reset();}
		}
		private static class NegativeLookahead implements ZeroWidth<NegativeLookahead> {
			private final Group exp;

			public NegativeLookahead(Group exp) {this.exp = exp;}

			@Override
			public boolean process(MatchContext context, boolean dir, boolean read, Flags flags, Frame caller, long depth) {
				if (!dir) {return false;}
				int store = context.pos;
				dir = exp.process(context, dir, true, flags, caller, depth);
				context.pos = store;
				exp.delete();
				return !dir;
			}

			// Intentionally omits copy(): negative lookarounds clean up immediately via exp.delete() and are never backtracked into.

			@Override
			public void delete() {exp.delete();}

			@Override
			public void reset() {exp.reset();}
		}
		private static class Lookbehind implements ZeroWidth<Lookbehind> {
			private final Group exp;

			public Lookbehind(Group exp) {this.exp = exp;}

			@Override
			public boolean process(MatchContext context, boolean dir, boolean read, Flags flags, Frame caller, long depth) {
				if (!dir) {exp.delete(); return false;}
				int store = context.pos;
				dir = exp.process(context, dir, false, flags, caller, depth);
				context.pos = store;
				return dir;
			}

			@Override
			public Lookbehind copy(Frame caller) {return exp.isStatic ? this : new Lookbehind(exp.copy(caller));}

			@Override
			public void delete() {exp.delete();}

			@Override
			public void reset() {exp.reset();}
		}
		private static class NegativeLookbehind implements ZeroWidth<NegativeLookbehind> {
			private final Group exp;

			private NegativeLookbehind(Group exp) {this.exp = exp;}

			@Override
			public boolean process(MatchContext context, boolean dir, boolean read, Flags flags, Frame caller, long depth) {
				if (!dir) {return false;}
				int store = context.pos;
				dir = exp.process(context, dir, false, flags, caller, depth);
				context.pos = store;
				exp.delete();
				return !dir;
			}

			// Intentionally omits copy(): negative lookarounds clean up immediately via exp.delete() and are never backtracked into.

			@Override
			public void delete() {exp.delete();}

			@Override
			public void reset() {exp.reset();}
		}
		private static class QuestionQuantifier implements Quantifier<QuestionQuantifier> {
			private final Expression<?> exp;
			private boolean state;
			private boolean last;
			private final boolean greedy;

			public QuestionQuantifier(Expression<?> exp, boolean greedy) {
				this.exp = exp;
				this.greedy = greedy;
			}

			@Override
			public boolean process(MatchContext context, boolean dir, boolean read, Flags flags, Frame caller, long depth) {
				if (dir) {
					state = true;
					last = true;
					if (!greedy) return true;
				}
				if (!last) return false;
				last = exp.process(context, state, read, flags, caller, depth);
				if (!last && !greedy) return false;
				state = false;
				return true;
			}

			@Override
			public QuestionQuantifier copy(Frame caller) {
				return new QuestionQuantifier(exp.copy(caller), greedy);
			}

			@Override
			public void delete() {
				exp.delete();
			}

			@Override
			public void reset() {
				exp.reset();
			}

		}
		private static class StarQuantifier implements Quantifier<StarQuantifier> {
			private final Expression<?> exp;
			private ArrayList<Expression<?>> exps;
			private final boolean greedy;

			public StarQuantifier(Expression<?> exp, boolean greedy) {this.exp = exp; this.greedy = greedy;}

			@Override
			public boolean process(MatchContext context, boolean dir, boolean read, Flags flags, Frame caller, long depth) {
				if (dir) {
					exps = new ArrayList<>();
					if (!greedy) return true;
				}
				if (!greedy) dir = true;
				while (true) {
					context.tick();
					if (dir) exps.add(exp.copy(caller));
					if (exps.size() < 1) return false;
					int store = context.pos;
					boolean forward = dir;
					dir = exps.lastElement().process(context, dir, read, flags, caller, depth);
					if (forward && dir && store == context.pos) throw new RecExZeroWidthQuantifierLoopException();
					if (!dir) exps.removeLast().delete();
					if (dir != greedy) return true;
				}
			}

			@Override
			public StarQuantifier copy(Frame caller) {
				return new StarQuantifier(exp, greedy);
			}

			@Override
			public void delete() {
				if (exps != null) exps.stream().forEach(Expression::delete);
			}

			@Override
			public void reset() {
				exp.reset();
			}

		}
		private static class PlusQuantifier implements Quantifier<PlusQuantifier> {
			private final Expression<?> exp;
			private ArrayList<Expression<?>> exps;
			private final boolean greedy;

			public PlusQuantifier(Expression<?> exp, boolean greedy) {
				this.exp = exp;
				this.greedy = greedy;
			}

			@Override
			public boolean process(MatchContext context, boolean dir, boolean read, Flags flags, Frame caller, long depth) {
				if (dir) {exps = new ArrayList<>();}
				if (!greedy) dir = true;
				while (true) {
					context.tick();
					if (dir) exps.add(exp.copy(caller));
					int store = context.pos;
					boolean forward = dir;
					dir = exps.lastElement().process(context, dir, read, flags, caller, depth);
					if (forward && dir && store == context.pos) throw new RecExZeroWidthQuantifierLoopException(); 
					if (!dir) exps.removeLast().delete();
					if (exps.size() < 1) return false;
					if (dir != greedy) return true;
				}
			}

			@Override
			public PlusQuantifier copy(Frame caller) {
				return new PlusQuantifier(exp, greedy);
			}

			@Override
			public void delete() {
				if (exps != null) exps.stream().forEach(Expression::delete);
			}

			@Override
			public void reset() {
				exp.reset();
			}

		}
		private static class ExplicitQuantifier implements Quantifier<ExplicitQuantifier> {
			private final Expression<?> exp;
			private ArrayList<Expression<?>> exps;
			private final boolean greedy;
			private final ArrayList<RangeElement> ranges;
			private final int max;
			public ExplicitQuantifier(Expression<?> exp, boolean greedy, ArrayList<RangeElement> ranges) {
				this.exp = exp;
				this.greedy = greedy;
				this.ranges = ranges;
				this.max = getMax();
			}

			@Override
			public boolean process(MatchContext context, boolean dir, boolean read, Flags flags, Frame caller, long depth) {
				if (dir) {
					exps = new ArrayList<>();
					if (!greedy && valid(0)) return true;
					if (max == 0) return true;
				}
				if (!greedy && (max == -1 || exps.size() < max)) dir = true;
				while (true) {
					context.tick();
					if (dir) exps.add(exp.copy(caller));
					// Guard also catches backtracking (`dir == false`) into zero-length matches such as `{0}` when `exps` is empty.
					if (exps.size() < 1) return false;
					int store = context.pos;
					boolean forward = dir;
					dir = exps.lastElement().process(context, dir, read, flags, caller, depth);
					if (forward && dir && store == context.pos) throw new RecExZeroWidthQuantifierLoopException(); 
					if (!dir) exps.removeLast().delete();
					if (exps.size() >= max && max != -1) return true;
					if (dir != greedy && valid(exps.size())) return true;
				}
			}

			@Override
			public ExplicitQuantifier copy(Frame caller) {
				return new ExplicitQuantifier(exp, greedy, ranges);
			}

			@Override
			public void delete() {
				if (exps != null) exps.stream().forEach(Expression::delete);
			}

			@Override
			public void reset() {
				exp.reset();
			}

			private int getMax() {
				int highest = 0;
				for (RangeElement range : ranges) {
					int m = range.max();
					if (m == -1) return -1;
					if (m > highest) highest = m;
				}
				return highest;
			}

			private boolean valid(int n) {
				for (RangeElement range : ranges) if (range.overlaps(n, n)) return true;
				return false;
			}
		}
		private static class FunctionCall implements Expression<FunctionCall> {
			private final Object name;
			private int store;
			private FunctionCall(Object name) {
				this.name = name;
			}
			@Override
			public boolean process(MatchContext context, boolean dir, boolean read, Flags flags, Frame caller, long depth) {
				if (!dir) {
					context.pos = store;
					return false;
				}
				store = context.pos;
				context.prepareFunction(read, flags, caller, depth);
				String match = context.funcs.get(name).apply(context);
				context.tick();
				if (match == null) return false;
				int lookLeft = read ? store : store - match.length();
				int lookRight = !read ? store : store + match.length();
				if (lookLeft < 0 || lookRight > context.string.length()) return false;
				if (context.string.startsWith(match, lookLeft) || (flags.Flagged("I") && equalsIgnoreCase(context.string.substring(lookLeft, lookRight), match))) {
					context.pos += match.length() * (read ? 1 : -1);
					return true;
				}
				return false;
			}
		}
		private static class SubroutineDefinition implements ZeroWidth<SubroutineDefinition>{
			@Override
			public boolean process(MatchContext context, boolean dir, boolean read, Flags flags, Frame caller, long depth) {
				return dir;
			}
		}
		private static class SubroutineCall implements Expression<SubroutineCall> {
			private final Object name;
			private Expression<?> exp = null;

			public SubroutineCall(Object name) {this.name = name;}

			@Override
			public boolean process(MatchContext context, boolean dir, boolean read, Flags flags, Frame caller, long depth) {
				context.depthCheck(depth);
				context.tick();
				if (dir) exp = context.subroutines.get(name).copy(caller);
				dir = exp.process(context, dir, read, flags, caller, depth + 1);
				if (dir) return true;
				exp.delete();
				exp = null;
				return false;
			}

			@Override
			public SubroutineCall copy(Frame caller) {return new SubroutineCall(name);}
		}
		private static class BackReference implements Expression<BackReference> {
			private final Object name;
			private final int idx;
			private final int frameDepth;
			private int store;
			public BackReference(Object name, int idx, int frameDepth) {
				this.name = name;
				this.idx = idx;
				this.frameDepth = frameDepth;
			}
			@Override
			public boolean process(MatchContext context, boolean dir, boolean read, Flags flags, Frame caller, long depth) {
				if (!dir) {context.pos = store; return false;}
				store = context.pos;
				GroupResult captured = context.captures.get(name).groups();
				Capture gr;
				// frameDepth == 0 is unfiltered; 1 caret (&^) targets the current frame (depth 0), 2 (&^^) targets parent (depth 1), etc.
				if (frameDepth == 0) {
					gr = captured.capture(idx);
				} else {
					int i = idx;
					Frame frameFilter = caller.getParent(frameDepth - 1);
					if (frameFilter == null) return false;
					while (true) {
						if (!captured.inBounds(i)) return false;
						gr = captured.capture(i);
						if (gr.wasCalledBy(frameFilter)) break;
						i += idx >= 0 ? 1 : -1;
					}
				}
				if (!(gr instanceof CaptureResult cr)) return false;
				String match = cr.value();
				int lookLeft = read ? store : store - match.length();
				int lookRight = !read ? store : store + match.length();
				if (0 > lookLeft || lookRight > context.string.length()) return false;
				if (context.string.startsWith(match, lookLeft) || (flags.Flagged("I") && equalsIgnoreCase(context.string.substring(lookLeft, lookRight), match))) {
					context.pos += match.length() * (read ? 1 : -1);
					return true;
				}
				return false;
			}
			@Override
			public BackReference copy(Frame caller) {return new BackReference(name, idx, frameDepth);}
		}
		private static class Alteration implements Expression<Alteration> {
			private final ArrayList<Group> exps;
			private int i;

			public Alteration(ArrayList<Group> exps) {
				this.exps = exps;
			}

			@Override
			public boolean process(MatchContext context, boolean dir, boolean read, Flags flags, Frame caller, long depth) {
				if (dir) i = 0;
				while (true) {
					dir = exps.get(i).process(context, dir, read, flags, caller, depth);
					if (dir) return true;
					dir = true;
					i++;
					if (i >= exps.size()) return false;
				}
			}

			@Override
			public Alteration copy(Frame caller) {
				return new Alteration(exps.stream().map(item -> item.copy(caller)).collect(Collectors.toCollection(ArrayList::new)));
			}

			@Override
			public void delete() {
				exps.stream().forEach(Expression::delete);
			}

			@Override
			public void reset() {
				exps.stream().forEach(Expression::reset);
			}

		}
		private static class CharacterClass implements Expression<CharacterClass> {
			private final ArrayList<Expression<?>> exps;
			private final boolean invert;

			public CharacterClass(ArrayList<Expression<?>> exps, boolean invert) {
				this.exps = exps;
				this.invert = invert;
			}

			@Override
			public boolean process(MatchContext context, boolean dir, boolean read, Flags flags, Frame caller, long depth) {
				// Backtracking (!dir) is only invoked after a successful forward match, so context.pos
				// is guaranteed to have a consumed code point immediately behind it in the `read` direction.
				if (!dir) {
					context.pos -= (read ? 1 : -1) * Character.charCount(!read ? context.string.codePointAt(context.pos) : context.string.codePointBefore(context.pos));
					return false;
				}
				int i = 0;
				if (invert && context.pos - (read ? 0 : 1) >= context.string.length()) return false;
				if (invert && context.pos - (read ? 0 : 1) < 0 ) return false;
				int store = context.pos;
				while (true) {
					dir = exps.get(i).process(context, dir, read, flags, caller, depth);
					if (invert) {exps.get(i).delete(); context.pos = store;}
					if (dir) return !invert;
					dir = true;
					i++;
					if (i >= exps.size()) {
						if (invert) context.pos += (read ? 1 : -1) * Character.charCount(read ? context.string.codePointAt(context.pos) : context.string.codePointBefore(context.pos));
						return invert;
					}
				}
			}

			@Override
			public CharacterClass copy(Frame caller) {
				return new CharacterClass(exps.stream().map(item -> item.copy(caller)).collect(Collectors.toCollection(ArrayList::new)), invert);
			}

			@Override
			public void delete() {
				exps.stream().forEach(Expression::delete);
			}

			@Override
			public void reset() {
				exps.stream().forEach(Expression::reset);
			}

		}
		private static class StartAnchor implements ZeroWidth<StartAnchor> {

			public StartAnchor() {}

			@Override
			public boolean process(MatchContext context, boolean dir, boolean read, Flags flags, Frame caller, long depth) {
				if (!dir) return false;
				if (context.pos == 0) return true;
				if (flags.Flagged("M") && VerticalWhitespace.matches(context.string.codePointBefore(context.pos), flags)) return true;
				return false;
			}
		}
		private static class EndAnchor implements ZeroWidth<EndAnchor> {
			public EndAnchor() {}

			@Override
			public boolean process(MatchContext context, boolean dir, boolean read, Flags flags, Frame caller, long depth) {
				if (!dir) return false;
				if (context.pos == context.string.length()) return true;
				if (flags.Flagged("M") && VerticalWhitespace.matches(context.string.codePointAt(context.pos), flags)) return true;
				return false;
			}
		}
		private static class AbsoluteStart implements ZeroWidth<AbsoluteStart> {
			private final boolean strict;

			public AbsoluteStart(boolean strict) {
				this.strict = strict;
			}

			@Override
			public boolean process(MatchContext context, boolean dir, boolean read, Flags flags, Frame caller, long depth) {
				if (!dir) {return false;}
				int p = context.pos;
				while (true) {
					if (p == 0) return true;
					if (strict) return false;
					int c = context.string.codePointBefore(p);
					if (!VerticalWhitespace.matches(c, flags)) return false;
					p -= Character.charCount(c);

				}
			}
		}
		private static class AbsoluteEnd implements ZeroWidth<AbsoluteEnd> {
			private final boolean strict;

			public AbsoluteEnd(boolean strict) {
				this.strict = strict;
			}

			@Override
			public boolean process(MatchContext context, boolean dir, boolean read, Flags flags, Frame caller, long depth) {
				if (!dir) {return false;}
				int p = context.pos;
				while (true) {
					if (p == context.string.length()) return true;
					if (strict) return false;
					int c = context.string.codePointAt(p);
					if (!VerticalWhitespace.matches(c, flags)) return false;
					p += Character.charCount(c);

				}
			}
		}
		private static class WordBoundary implements ZeroWidth<WordBoundary> {
			private final boolean invert;

			public WordBoundary(boolean invert) {
				this.invert = invert;
			}

			@Override
			public boolean process(MatchContext context, boolean dir, boolean read, Flags flags, Frame caller, long depth) {
				if (!dir) {return false;}
				boolean left  = context.pos > 0 && Word.matches(context.string.codePointBefore(context.pos), flags);
				boolean right = context.pos < context.string.length() && Word.matches(context.string.codePointAt(context.pos), flags);
				return ((left != right) != invert);
			}
		}
		private static class Dot implements Fuzzy<Dot> {

			public Dot() {}

			@Override
			public boolean process(MatchContext context, boolean dir, boolean read, Flags flags, Frame caller, long depth) {
				if (!dir) {
					context.pos -= (read ? 1 : -1) * Character.charCount(!read ? context.string.codePointAt(context.pos) : context.string.codePointBefore(context.pos));
					return false;
				}
				if (context.pos - (read ? 0 : 1) >= context.string.length()) return false;
				if (context.pos - (read ? 0 : 1) < 0) return false;
				int c = read ? context.string.codePointAt(context.pos) : context.string.codePointBefore(context.pos);
				if (matches(c, flags)) {
					context.pos += (read ? 1 : -1) * Character.charCount(c);
					return true;
				}
				return false;
			}
			public static boolean matches(int c, Flags flags) {
				return ("\n\r\u0085\u2028\u2029").indexOf(c) == -1 || flags.Flagged("S");
			}
		}
		private static class Digit implements Fuzzy<Digit> {
			private final boolean invert;

			public Digit(boolean invert) {
				this.invert = invert;
			}

			@Override
			public boolean process(MatchContext context, boolean dir, boolean read, Flags flags, Frame caller, long depth) {
				if (!dir) {
					context.pos -= (read ? 1 : -1) * Character.charCount(!read ? context.string.codePointAt(context.pos) : context.string.codePointBefore(context.pos));
					return false;
				}
				if (context.pos - (read ? 0 : 1) >= context.string.length()) return false;
				if (context.pos - (read ? 0 : 1) < 0) return false;
				int c = read ? context.string.codePointAt(context.pos) : context.string.codePointBefore(context.pos);
				if (matches(c, flags) != invert) {
					context.pos += (read ? 1 : -1) * Character.charCount(c);
					return true;
				}
				return false;
			}

			public static boolean matches(int c, Flags flags) {
				return flags.Flagged("U") ? Character.isDigit(c) : ('0' <= c && c <= '9');
			}
		}
		private static class Word implements Fuzzy<Word> {
			private final boolean invert;

			public Word(boolean invert) {this.invert = invert;}

			@Override
			public boolean process(MatchContext context, boolean dir, boolean read, Flags flags, Frame caller, long depth) {
				if (!dir) {
					context.pos -= (read ? 1 : -1) * Character.charCount(!read ? context.string.codePointAt(context.pos) : context.string.codePointBefore(context.pos));
					return false;
				}
				if (context.pos - (read ? 0 : 1) >= context.string.length()) return false;
				if (context.pos - (read ? 0 : 1) < 0) return false;
				int c = read ? context.string.codePointAt(context.pos) : context.string.codePointBefore(context.pos);
				if (matches(c, flags) != invert) {
					context.pos += (read ? 1 : -1) * Character.charCount(c);
					return true;
				}
				return false;
			}

			public static boolean matches(int c, Flags flags) {
				return flags.Flagged("U") ? (Character.isAlphabetic(c) || Character.isDigit(c) || Character.getType(c) == Character.NON_SPACING_MARK || Character.getType(c) == Character.COMBINING_SPACING_MARK || Character.getType(c) == Character.ENCLOSING_MARK || Character.getType(c) == Character.CONNECTOR_PUNCTUATION || c == '\u200C' || c == '\u200D') : ((c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_');
			}
		}
		private static class Whitespace implements Fuzzy<Whitespace> {
			private final boolean invert;

			public Whitespace(boolean invert) {
				this.invert = invert;
			}

			@Override
			public boolean process(MatchContext context, boolean dir, boolean read, Flags flags, Frame caller, long depth) {
				if (!dir) {
					context.pos -= (read ? 1 : -1) * Character.charCount(!read ? context.string.codePointAt(context.pos) : context.string.codePointBefore(context.pos));
					return false;
				}
				if (context.pos - (read ? 0 : 1) >= context.string.length()) return false;
				if (context.pos - (read ? 0 : 1) < 0) return false;
				int c = read ? context.string.codePointAt(context.pos) : context.string.codePointBefore(context.pos);
				if (matches(c, flags) != invert) {
					context.pos += (read ? 1 : -1) * Character.charCount(c);
					return true;
				}
				return false;
			}

			public static boolean matches(int c, Flags flags) {
				return flags.Flagged("U") ? (Character.isWhitespace(c) || Character.isSpaceChar(c) || c == '\u0085') : (c == ' ' || c == '\t' || c == '\n' || c == '\u000B' || c == '\f' || c == '\r');
			}
		}
		private static class HorizontalWhitespace implements Fuzzy<HorizontalWhitespace> {
			private final boolean invert;

			public HorizontalWhitespace(boolean invert) {
				this.invert = invert;
			}

			@Override
			public boolean process(MatchContext context, boolean dir, boolean read, Flags flags, Frame caller, long depth) {
				if (!dir) {
					context.pos -= (read ? 1 : -1) * Character.charCount(!read ? context.string.codePointAt(context.pos) : context.string.codePointBefore(context.pos));
					return false;
				}
				if (context.pos - (read ? 0 : 1) >= context.string.length()) return false;
				if (context.pos - (read ? 0 : 1) < 0) return false;
				int c = read ? context.string.codePointAt(context.pos) : context.string.codePointBefore(context.pos);
				if (matches(c, flags) != invert) {
					context.pos += (read ? 1 : -1) * Character.charCount(c);
					return true;
				}
				return false;
			}

			public static boolean matches(int c, Flags flags) {
				return flags.Flagged("U") ? (Character.getType(c) == Character.SPACE_SEPARATOR || c == '\t') : (c == ' ' || c == '\t');
			}
		}
		private static class VerticalWhitespace implements Fuzzy<VerticalWhitespace> {
			private final boolean invert;

			public VerticalWhitespace(boolean invert) {
				this.invert = invert;
			}

			@Override
			public boolean process(MatchContext context, boolean dir, boolean read, Flags flags, Frame caller, long depth) {
				if (!dir) {
					context.pos -= (read ? 1 : -1) * Character.charCount(!read ? context.string.codePointAt(context.pos) : context.string.codePointBefore(context.pos));
					return false;
				}
				if (context.pos - (read ? 0 : 1) >= context.string.length()) return false;
				if (context.pos - (read ? 0 : 1) < 0) return false;
				int c = read ? context.string.codePointAt(context.pos) : context.string.codePointBefore(context.pos);
				if (matches(c, flags) != invert) {
					context.pos += (read ? 1 : -1) * Character.charCount(c);
					return true;
				}
				return false;
			}

			public static boolean matches(int c, Flags flags) {
				return flags.Flagged("U") ? (c == '\n' || c == '\u000B' || c == '\f' || c == '\r' || c == '\u0085' || c == '\u2028' || c == '\u2029') : (c == '\n' || c == '\u000B' || c == '\f' || c == '\r');
			}
		}
		private static class Literal implements Expression<Literal> {
			private final int value;
			public Literal(int value) {
				this.value = value;
			}
			@Override
			public boolean process(MatchContext context, boolean dir, boolean read, Flags flags, Frame caller, long depth) {
				if (!dir) {
					context.pos -= (read ? 1 : -1) * Character.charCount(!read ? context.string.codePointAt(context.pos) : context.string.codePointBefore(context.pos));
					return false;
				}
				if (context.pos - (read ? 0 : 1) >= context.string.length()) return false;
				if (context.pos - (read ? 0 : 1) < 0) return false;
				int c = read ? context.string.codePointAt(context.pos) : context.string.codePointBefore(context.pos);
				if (c == value) {
					context.pos += (read ? 1 : -1) * Character.charCount(c);
					return true;
				}
				if (flags.Flagged("I") && equalsIgnoreCase(c, value)) {
					context.pos += (read ? 1 : -1) * Character.charCount(c);
					return true;
				}
				return false;
			}

			public int getValue() {return value;}
		}
		private static class CharacterRange implements Fuzzy<CharacterRange> {
			private int start;
			private int end;

			public CharacterRange(int start) {this.start = start;}

			void finish(int end) {
				this.end = end;
			}

			@Override
			public boolean process(MatchContext context, boolean dir, boolean read, Flags flags, Frame caller, long depth) {
				if (!dir) {
					context.pos -= (read ? 1 : -1) * Character.charCount(!read ? context.string.codePointAt(context.pos) : context.string.codePointBefore(context.pos));
					return false;
				}
				if (context.pos - (read ? 0 : 1) >= context.string.length()) return false;
				if (context.pos - (read ? 0 : 1) < 0) return false;
				int c = read ? context.string.codePointAt(context.pos) : context.string.codePointBefore(context.pos);
				if (start <= c && c <= end) {
					context.pos += (read ? 1 : -1) * Character.charCount(read ? context.string.codePointAt(context.pos) : context.string.codePointBefore(context.pos));
					return true;
				}
				if (flags.Flagged("I")) {
					int cLower = Character.toLowerCase(c);
					int cUpper = Character.toUpperCase(c);
					int sLower = Character.toLowerCase(start);
					int sUpper = Character.toUpperCase(start);
					int eLower = Character.toLowerCase(end);
					int eUpper = Character.toUpperCase(end);
					if ((sLower <= cLower && cLower <= eLower) || (sUpper <= cUpper && cUpper <= eUpper)) {
						context.pos += (read ? 1 : -1) * Character.charCount(read ? context.string.codePointAt(context.pos) : context.string.codePointBefore(context.pos));
						return true;
					}
				}
				return false;
			}
		}
		// For Explicit quantifiers
		private static interface RangeElement {
			boolean overlaps(int start, int end);
			int max();
			int getPos();
			int getLen();
		}
		private static class RangeValue implements RangeElement {
			private final int value;
			private final int pos;
			private final int len;
			public RangeValue(int value, int pos, int len) {
			this.value = value;
				this.pos = pos;
				this.len = len;
			}
			@Override
			public boolean overlaps(int start, int end) {
				return (start == -1 || start <= value) && (end == -1 || end >= value);
			}
			@Override
			public int max() {return value;}
			@Override
			public int getPos() {return pos;}
			@Override
			public int getLen() {return len;}

		}
		private static class RangeInterval implements RangeElement {
			private final int start;
			private final int end;
			private final int pos;
			private final int len;
			public RangeInterval(int start, int end, int pos, int len) {
				this.start = start;
				this.end = end;
				this.pos = pos;
				this.len = len;
			}
			@Override
			public boolean overlaps(int start, int end) {
				return (this.end == -1 || start == -1 || start <= this.end) && (end == -1 || this.start == -1 || end >= this.start);
			}
			@Override
			public int max() {return end;}
			@Override
			public int getPos() {return pos;}
			@Override
			public int getLen() {return len;}
		}
	// Parts
		private static interface Part<T extends Part<T>> {
				String process(MatchResult result);
		}
		private static interface PartGroup<T extends PartGroup<T>> extends Part<T> {}
		private static class Text implements Part<Text> {
				private String text;
				public Text(int c) {text = Character.toString(c);}
				public void push(int c) {text += Character.toString(c);}
				@Override
				public String process(MatchResult result) {return text;}
		}
		private static class ReplacementGroup implements PartGroup<ReplacementGroup> {
				private final ArrayList<Part<?>> parts;
				private ReplacementGroup(ArrayList<Part<?>> parts) {
					this.parts = parts;
				}
				@Override
				public String process(MatchResult result) {return parts.stream().map(item -> item.process(result)).filter(Objects::nonNull).collect(Collectors.joining());}
		}
		private static class UpperCasingGroup implements PartGroup<UpperCasingGroup> {
				private final ReplacementGroup group;
				private UpperCasingGroup(ReplacementGroup group) {
					this.group = group;
				}
				@Override
				public String process(MatchResult result) {return group.process(result).toUpperCase();}
		}
		private static class LowerCasingGroup implements PartGroup<LowerCasingGroup> {
				private final ReplacementGroup group;
				private LowerCasingGroup(ReplacementGroup group) {
					this.group = group;
				}
				@Override
				public String process(MatchResult result) {return group.process(result).toLowerCase();}
		}
		private static class ReversingGroup implements PartGroup<ReversingGroup> {
				private final ReplacementGroup group;
				private ReversingGroup(ReplacementGroup group) {
					this.group = group;
				}
				@Override
				public String process(MatchResult result) {return new StringBuilder(group.process(result)).reverse().toString();}
		}
		private static class IfElseBlock implements Part<IfElseBlock> {
			private final ArrayList<ReferenceCheck> conditions = new ArrayList<>();
			private final ArrayList<PartGroup<?>> groups = new ArrayList<>();
			private boolean next = true;
			private IfElseBlock() {}
			private IfElseBlock pushGroup(PartGroup<?> group) {
				groups.add(group);
				this.next = false;
				return this;
			}
			public IfElseBlock pushCondition(ReferenceCheck condition) {
				conditions.add(condition);
				this.next = true;
				return this;
			}
			private boolean groupNext() {return next;}
			private boolean conditionNext() {return !next;}
			@Override
			public String process(MatchResult result) {
				// Postfix conditional chain (`(then1)?<cond1>(then2)?<cond2>(else)`): each condition follows its branch, so `groups.size()` is always `conditions.size()` or `conditions.size() + 1`.
				for (int i = 0; i < conditions.size(); i++) {
					if (conditions.get(i).check(result)) return groups.get(i).process(result);
				}
				if (conditions.size() < groups.size()) return groups.lastElement().process(result);
				return null;
			}
		}
		private static class Reference implements Part<Reference> {
			private final Object name;
			private final int idx;
				private Reference(Object name, int idx) {
				this.name = name;
				this.idx = idx;
			}
			@Override
			public String process(MatchResult result) {
				return result.group(name).capture(idx).value();
			}
		}
		// For IfElseBlock
		private static class ReferenceCheck {
				private final Object name;
				private final int idx;
				private ReferenceCheck(Object name, int idx) {
					this.name = name;
					this.idx = idx;
				}
				private boolean check(MatchResult result) {
					return result.group(name).capture(idx).isCaptured();
				}
		}

	// Exceptions
		public static abstract class RecExException extends RuntimeException {
			protected RecExException(String message) {super("\n" + message);}
			protected static int clamp(int l, int m, int h) {return Math.min(Math.max(l, m), h);}
			protected static String toAsciiSafe(String str) {
				byte[] utf8 = str.getBytes(java.nio.charset.StandardCharsets.UTF_8);
				StringBuilder sb = new StringBuilder(utf8.length);
				for (byte b : utf8) {
					int u = b & 0xFF;
					switch (u) {
						case '\n' -> sb.append("\\n");
						case '\r' -> sb.append("\\r");
						case '\t' -> sb.append("\\t");
						case '\f' -> sb.append("\\f");
						case '\0' -> sb.append("\\0");
						default -> {
							if (Character.isISOControl(u)) continue;
							sb.append((char) u);
						}
					}
				}
				return sb.toString();
			}
			protected static int adjustPosition(String original, int pos) {
				return toAsciiSafe(original.substring(0, pos)).length();
			}
			protected static String withContextPointer(String string, int pointer) {
				int w = ERROR_CONTEXT_WIDTH;

				int p = adjustPosition(string, pointer);

				string = toAsciiSafe(string) + " ";
				int l = string.length();

				int pm = clamp(0, p, l);
				int pl = clamp(0, p - w, l);
				int ph = clamp(0, p + w + 1, l);

				String udl = 3 < pl ? "..." : string.substring(0, pl);
				String upl = string.substring(pl, pm);
				String upm = string.substring(pm, clamp(pl, pm + 1, ph));
				String uph = string.substring(clamp(pl, pm + 1, ph), ph);
				String udh = ph + 3 < l ? "..." : string.substring(ph, l);

				String ddl = " ".repeat(udl.length());
				String dpl = " ".repeat(upl.length());
				String dpm = "^".repeat(upm.length());
				String dph = " ".repeat(uph.length());
				String ddh = " ".repeat(udh.length());

				String upper = udl + upl + upm + uph + udh;
				String lower = ddl + dpl + dpm + dph + ddh;

				return upper + "\n" + lower;
			}
			protected static String withContextRange(String string, int range_start, int range_end) {
				int w = RecEx.ERROR_CONTEXT_WIDTH;

				int s = adjustPosition(string, range_start);
				int e = adjustPosition(string, range_end);

				string = toAsciiSafe(string) + " ";
				int l = string.length();

				int rs = clamp(0, s, l);
				int re = clamp(rs, e, l);

				int rsl = clamp(0, rs - w, rs);
				int rsh = clamp(rs, rs + w, re);
				int rel = clamp(rsh, re - w, re);
				int reh = clamp(re, re + w, l);

				String udl = (3 < rsl) ? "..." : string.substring(0, rsl);
				String url = string.substring(rsl, rs);
				String urh = string.substring(rs, rsh);
				String udm = (rsh + 3 < rel) ? "..." : string.substring(rsh, rel);
				String uel = string.substring(rel, re);
				String ueh = string.substring(re, reh);
				String udh = (reh + 3 < l) ? "..." : string.substring(reh, l);

				String ddl = " ".repeat(udl.length());
				String drl = " ".repeat(url.length());
				String drh = "~".repeat(urh.length());
				String ddm = "~".repeat(udm.length());
				String del = "~".repeat(uel.length());
				String deh = " ".repeat(ueh.length());
				String ddh = " ".repeat(udh.length());

				String upper = udl + url + urh + udm + uel + ueh + udh;
				String lower = ddl + drl + drh + ddm + del + deh + ddh;

				return upper + "\n" + lower;
			}
			protected static String withContextPointerRange(String string, int pointer, int range_start, int range_end) {
				int w = RecEx.ERROR_CONTEXT_WIDTH;

				int p   = adjustPosition(string, pointer);
				int s = adjustPosition(string, range_start);
				int e = adjustPosition(string, range_end);

				string = toAsciiSafe(string) + " ";
				int l = string.length();

				int psm = clamp(0, p, s);
				int psa = clamp(0, p + 1, s);
				int psl = clamp(0, psm - w, psm);
				int psh = clamp(0, psa + w, s);
				int rsm = clamp(0, s, e);
				int rsa = clamp(0, s + (p != s ? 1 : 0), e);
				int rem = clamp(s, e + (p == e ? 1 : 0), l);
				int rea = clamp(s, e + 1, l);
				int pmm = clamp(rsa, p, e);
				int pml = clamp(rsa, pmm - w, pmm);
				int rsh = clamp(rsa, rsa + w, pml);
				int rsl = clamp(rsh, rsm - w, rsm);
				int pma = clamp(pmm, p + 1, rem);
				int pmh = clamp(pma, pma + w, rem);
				int rel = clamp(pmh, rem - w, rem);
				int pem = clamp(e + 1, p, l);
				int pel = clamp(rea, pem - w, pem);
				int pea = clamp(pem, p + 1, l);
				int peh = clamp(pea, pea + w, l);
				int reh = clamp(rea, rea + w, pel);

				String udll = (3 < psl) ? "..." : string.substring(0, psl);
				String upsl = string.substring(psl, psm);
				String upsm = string.substring(psm, psa);
				String upsh = string.substring(psa, psh);
				String udlh = (psh + 3 < rsl) ? "..." : string.substring(psh, rsl);
				String ursl = string.substring(rsl, rsm);
				String ursm = string.substring(rsm, rsa);
				String ursh = string.substring(rsa, rsh);
				String udml = (rsh + 3 < pml) ? "..." : string.substring(rsh, pml);
				String upml = string.substring(pml, pmm);
				String upmm = string.substring(pmm, pma);
				String upmh = string.substring(pma, pmh);
				String udmh = (pmh + 3 < rel) ? "..." : string.substring(pmh, rel);
				String urel = string.substring(rel, rem);
				String urem = string.substring(rem, rea);
				String ureh = string.substring(rea, reh);
				String udhl = (reh + 3 < pel) ? "..." : string.substring(reh, pel);
				String upel = string.substring(pel, pem);
				String upem = string.substring(pem, pea);
				String upeh = string.substring(pea, peh);
				String udhh = (peh + 3 < l) ? "..." : string.substring(peh, l);

				String ddll = " ".repeat(udll.length());
				String dpsl = " ".repeat(upsl.length());
				String dpsm = "^".repeat(upsm.length());
				String dpsh = " ".repeat(upsh.length());
				String ddlh = " ".repeat(udlh.length());
				String drsl = " ".repeat(ursl.length());
				String drsm = "~".repeat(ursm.length());
				String drsh = "~".repeat(ursh.length());
				String ddml = "~".repeat(udml.length());
				String dpml = "~".repeat(upml.length());
				String dpmm = "^".repeat(upmm.length());
				String dpmh = "~".repeat(upmh.length());
				String ddmh = "~".repeat(udmh.length());
				String drel = "~".repeat(urel.length());
				String drem = "~".repeat(urem.length());
				String dreh = " ".repeat(ureh.length());
				String ddhl = " ".repeat(udhl.length());
				String dpel = " ".repeat(upel.length());
				String dpem = "^".repeat(upem.length());
				String dpeh = " ".repeat(upeh.length());
				String ddhh = " ".repeat(udhh.length());

				String upper = udll + upsl + upsm + upsh + udlh + ursl + ursm + ursh + udml + upml + upmm + upmh + udmh + urel + urem + ureh + udhl + upel + upem + upeh + udhh;
				String lower = ddll + dpsl + dpsm + dpsh + ddlh + drsl + drsm + drsh + ddml + dpml + dpmm + dpmh + ddmh + drel + drem + dreh + ddhl + dpel + dpem + dpeh + ddhh;

				return upper + "\n" + lower;
			}
			protected static String withContextRangeRange(String string, int range_start1, int range_end1, int range_start2, int range_end2) {
				int w = RecEx.ERROR_CONTEXT_WIDTH;

				int a1 = adjustPosition(string, range_start1);
				int b1 = adjustPosition(string, range_end1);
				int a2 = adjustPosition(string, range_start2);
				int b2 = adjustPosition(string, range_end2);

				string = toAsciiSafe(string) + " ";
				int l = string.length();

				int l1 = clamp(0, a1 - w, a1);
				int h1 = clamp(b1, b1 + w, a2);
				int l2 = clamp(h1, a2 - w, a2);
				int h2 = clamp(b2, b2 + w, l);

				String udl = (3 < l1) ? "..." : string.substring(0, l1);
				String upl = string.substring(l1, a1);
				String ur1 = string.substring(a1, b1);
				String u1h = string.substring(b1, h1);
				String udm = (h1 + 3 < l2) ? "..." : string.substring(h1, l2);
				String u2l = string.substring(l2, a2);
				String ur2 = string.substring(a2, b2);
				String uph = string.substring(b2, h2);
				String udh = (h2 + 3 < l) ? "..." : string.substring(h2, l);

				String ddl = " ".repeat(udl.length());
				String dpl = " ".repeat(upl.length());
				String dr1 = "~".repeat(ur1.length());
				String d1h = " ".repeat(u1h.length());
				String ddm = " ".repeat(udm.length());
				String d2l = " ".repeat(u2l.length());
				String dr2 = "~".repeat(ur2.length());
				String dph = " ".repeat(uph.length());
				String ddh = " ".repeat(udh.length());

				String upper = udl + upl + ur1 + u1h + udm + u2l + ur2 + uph + udh;
				String lower = ddl + dpl + dr1 + d1h + ddm + d2l + dr2 + dph + ddh;

				return upper + "\n" + lower;
			}
		}
			public static abstract class RecExConfigurationException extends RecExException {
				protected RecExConfigurationException(String message) {super(message);}
			}
				public static class RecExInvalidFlagException extends RecExConfigurationException {
					protected RecExInvalidFlagException(String flags, int pos) {
						super("Invalid flag at:\n" + withContextPointer(flags, pos));
					}
				}
				public static class RecExPatternFrozenException extends RecExConfigurationException {
					protected RecExPatternFrozenException() {
						super("Pattern is frozen; functions cannot be modified after first match.");
					}
				}
			public static abstract class RecExCompilerException extends RecExException {
				protected RecExCompilerException(String message, String context) {super(message + "\n" + context);}
			}
				public static abstract class RecExPatternCompilerException extends RecExCompilerException {
					protected RecExPatternCompilerException(String message, String context) {super(message, context);}
				}
					public static class RecExUnopenedNameException extends RecExPatternCompilerException {
						protected RecExUnopenedNameException(String expression, int pointer) {
							super("Unopened reference name at:", withContextPointer(expression, pointer));
						}
					}
					public static class RecExInvalidNameStartException extends RecExPatternCompilerException {
						protected RecExInvalidNameStartException(String expression, int pointer) {
							super("Invalid name start at:", withContextPointer(expression, pointer));
						}
					}
					public static abstract class RecExPatternReferenceException extends RecExPatternCompilerException {
						protected RecExPatternReferenceException(String message, String context) {
							super(message, context);
						}
					}
						public static abstract class RecExFunctionCallException extends RecExPatternReferenceException {
							protected RecExFunctionCallException(String message, String context) {super(message, context);}
						}
							public static class RecExUnknownFunctionException extends RecExFunctionCallException {
								protected RecExUnknownFunctionException(String expression, int start, int end) {
									super("Unknown function referenced at:", withContextRange(expression, start, end));
								}
							}
						public static abstract class RecExSubroutineCallException extends RecExPatternReferenceException {
							protected RecExSubroutineCallException(String message, String context) {super(message, context);}
						}
							public static class RecExUnknownSubroutineException extends RecExSubroutineCallException {
								protected RecExUnknownSubroutineException(String expression, int start, int end) {
									super("Unknown subroutine referenced at:", withContextRange(expression, start, end));
								}
							}
						public static abstract class RecExBackReferenceException extends RecExPatternReferenceException {
							protected RecExBackReferenceException(String message, String context) {super(message, context);}
						}
							public static class RecExMissingBackReferenceIndexException extends RecExBackReferenceException {
								protected RecExMissingBackReferenceIndexException(String expression, int start, int end) {
									super("Missing back-reference index at:", withContextPointerRange(expression, end, start, end));
								}
							}
							public static class RecExUnclosedBackReferenceIndexException extends RecExBackReferenceException {
								protected RecExUnclosedBackReferenceIndexException(String expression, int start, int pointer) {
									super("Unclosed back-reference index at:", withContextPointerRange(expression, pointer, start, pointer));
								}
							}
							public static class RecExInvalidCharacterInBackReferenceIndexException extends RecExBackReferenceException {
								protected RecExInvalidCharacterInBackReferenceIndexException(String expression, int start, int end) {
									super("Invalid character in back-reference index at:", withContextPointerRange(expression, end, start, end));
								}
							}
							public static class RecExBackReferenceIndexOverflowException extends RecExBackReferenceException {
								protected RecExBackReferenceIndexOverflowException(String expression, int start, int end) {
									super("Back-reference index integer overflow at:", withContextRange(expression, start, end));
								}
							}
					public static abstract class RecExQuantifierException extends RecExPatternCompilerException {
						protected RecExQuantifierException(String message, String context) {super(message, context);}
					}
						public static abstract class RecExInvalidQuantifierException extends RecExQuantifierException {
							protected RecExInvalidQuantifierException(String message, String context) {super(message, context);}
						}
							public static class RecExQuantifierNoTargetException extends RecExInvalidQuantifierException {
								protected RecExQuantifierNoTargetException(String expression, int pointer) {
									super("Quantifier missing preceding expression at:", withContextPointer(expression, pointer));
								}
							}
							public static class RecExQuantifiedSubroutineDefinitionException extends RecExInvalidQuantifierException {
								protected RecExQuantifiedSubroutineDefinitionException(String expression, int pointer) {
									super("Invalid quantifier on subroutine definition at:", withContextPointer(expression, pointer));
								}
							}
							public static class RecExQuantifiedZeroWidthTargetException extends RecExInvalidQuantifierException {
								protected RecExQuantifiedZeroWidthTargetException(String expression, int pointer) {
									super("Invalid quantifier on zero-width target at:", withContextPointer(expression, pointer));
								}
							}
							public static class RecExDoubleQuantifierException extends RecExInvalidQuantifierException {
								protected RecExDoubleQuantifierException(String expression, int pointer) {
									super("Invalid quantifier on quantifier target at:", withContextPointer(expression, pointer));
								}
							}
						public static abstract class RecExExplicitQuantifierException extends RecExQuantifierException {
							protected RecExExplicitQuantifierException(String message, String context) {super(message, context);}
						}
							public static class RecExBlankExplicitQuantifierException extends RecExExplicitQuantifierException {
								protected RecExBlankExplicitQuantifierException(String expression, int start, int end) {
									super("Blank explicit quantifier at:", withContextRange(expression, start, end));
								}
							}
							public static class RecExUnopenedExplicitQuantifierException extends RecExExplicitQuantifierException {
								protected RecExUnopenedExplicitQuantifierException(String expression, int pointer) {
									super("Unopened explicit quantifier at:", withContextPointer(expression, pointer));
								}
							}
							public static class RecExUnclosedExplicitQuantifierException extends RecExExplicitQuantifierException {
								protected RecExUnclosedExplicitQuantifierException(String expression, int start, int end) {
									super("Unclosed explicit quantifier at:", withContextPointerRange(expression, end, start, end));
								}
							}
							public static class RecExInvalidCharacterInExplicitQuantifierException extends RecExExplicitQuantifierException {
								protected RecExInvalidCharacterInExplicitQuantifierException(String expression, int start, int end) {
									super("Invalid character in explicit quantifier at:", withContextPointerRange(expression, end, start, end));
								}
							}
							public static class RecExEmptyExplicitQuantifierItemException extends RecExExplicitQuantifierException {
								protected RecExEmptyExplicitQuantifierItemException(String expression, int pointer) {
									super("Missing item in explicit quantifier at:", withContextPointer(expression, pointer));
								}
							}
							public static class RecExDoubleExplicitQuantifierRangeOperatorException extends RecExExplicitQuantifierException {
								protected RecExDoubleExplicitQuantifierRangeOperatorException(String expression, int start, int end) {
									super("Double range operator in explicit quantifier at:", withContextRange(expression, start, end));
								}
							}
							public static class RecExUndefinedExplicitQuantifierRangeException extends RecExExplicitQuantifierException {
								protected RecExUndefinedExplicitQuantifierRangeException(String expression, int pointer) {
									super("Undefined range in explicit quantifier at:", withContextPointer(expression, pointer));
								}
							}
							public static class RecExZeroLengthExplicitQuantifierRangeException extends RecExExplicitQuantifierException {
								protected RecExZeroLengthExplicitQuantifierRangeException(String expression, int start, int end) {
									super("Zero-length range in explicit quantifier at:", withContextRange(expression, start, end));
								}
							}
							public static class RecExDescendingExplicitQuantifierRangeException extends RecExExplicitQuantifierException {
								protected RecExDescendingExplicitQuantifierRangeException(String expression, int start, int end) {
									super("Descending range in explicit quantifier at:", withContextRange(expression, start, end));
								}
							}
							public static class RecExOverlappingExplicitQuantifierRangeException extends RecExExplicitQuantifierException {
								protected RecExOverlappingExplicitQuantifierRangeException(String expression, int thisStart, int thisEnd, int thatStart, int thatEnd) {
									super("Overlapping range in explicit quantifier at:", withContextRangeRange(expression, thatStart, thatEnd, thisStart, thisEnd));
								}
							}
							public static abstract class RecExExplicitQuantifierIntegerOverflowException extends RecExExplicitQuantifierException {
								protected RecExExplicitQuantifierIntegerOverflowException(String message, String context) {super(message, context);}
							}
								public static class RecExExplicitQuantifierCountOverflowException extends RecExExplicitQuantifierIntegerOverflowException {
									protected RecExExplicitQuantifierCountOverflowException(String expression, int start, int end) {
										super("Explicit quantifier count integer overflow at:", withContextRange(expression, start, end));
									}
								}
								public static class RecExExplicitQuantifierRangeStartOverflowException extends RecExExplicitQuantifierIntegerOverflowException {
									protected RecExExplicitQuantifierRangeStartOverflowException(String expression, int start, int end) {
										super("Explicit quantifier range start integer overflow at:", withContextRange(expression, start, end));
									}
								}
								public static class RecExExplicitQuantifierRangeEndOverflowException extends RecExExplicitQuantifierIntegerOverflowException {
									protected RecExExplicitQuantifierRangeEndOverflowException(String expression, int start, int end) {
										super("Explicit quantifier range end integer overflow at:", withContextRange(expression, start, end));
									}
								}
					public static abstract class RecExCharacterClassException extends RecExPatternCompilerException {
						protected RecExCharacterClassException(String message, String context) {super(message, context);}
					}
						public static class RecExUnopenedClassException extends RecExCharacterClassException {
							protected RecExUnopenedClassException(String expression, int pointer) {
								super("Unopened class at:", withContextPointer(expression, pointer));
							}
						}
						public static class RecExUnclosedClassException extends RecExCharacterClassException {
							protected RecExUnclosedClassException(String expression, int start, int end) {
								super("Unclosed class at:", withContextPointerRange(expression, end, start, end));
							}
						}
						public static class RecExBlankClassException extends RecExCharacterClassException {
							protected RecExBlankClassException(String expression, int start, int end) {
								super("Blank class at:", withContextRange(expression, start, end));
							}
						}
						public static abstract class RecExCharacterClassRangeException extends RecExCharacterClassException {
							protected RecExCharacterClassRangeException(String message, String context) {super(message, context);}
						}
							public static class RecExUnfinishedClassRangeException extends RecExCharacterClassRangeException {
								protected RecExUnfinishedClassRangeException(String expression, int pointer) {
									super("Unfinished class range at:", withContextPointer(expression, pointer));
								}
							}
							public static class RecExDoubleClassRangeOperatorException extends RecExCharacterClassRangeException {
								protected RecExDoubleClassRangeOperatorException(String expression, int start, int end) {
									super("Double range operator in class at:", withContextPointerRange(expression, end, start, end));
								}
							}
							public static class RecExUnstartedClassRangeException extends RecExCharacterClassRangeException {
								protected RecExUnstartedClassRangeException(String expression, int pointer) {
									super("Unstarted class range at:", withContextPointer(expression, pointer));
								}
							}
							public static class RecExClassInvalidRangeStartException extends RecExCharacterClassRangeException {
								protected RecExClassInvalidRangeStartException(String expression, int start, int end) {
									super("Invalid class range start at:", start == end ? withContextPointer(expression, start) : withContextRange(expression, start, end + 1));
								}
							}
							public static class RecExClassInvalidRangeFinishException extends RecExCharacterClassRangeException {
								protected RecExClassInvalidRangeFinishException(String expression, int start, int end) {
									super("Invalid class range end at:", start == end ? withContextPointer(expression, start) : withContextRange(expression, start, end + 1));
								}
							}
							public static class RecExZeroLengthClassRangeException extends RecExCharacterClassRangeException {
								protected RecExZeroLengthClassRangeException(String expression, int start, int end) {
									super("Zero-length class range at:", withContextRange(expression, start, end));
								}
							}
							public static class RecExDescendingClassRangeException extends RecExCharacterClassRangeException {
								protected RecExDescendingClassRangeException(String expression, int start, int end) {
									super("Descending class range at:", withContextRange(expression, start, end));
								}
							}
				public static abstract class RecExReplacementCompilerException extends RecExCompilerException {
					protected RecExReplacementCompilerException(String message, String context) {super(message, context);}
				}
					public static class RecExConditionalNoTargetException extends RecExReplacementCompilerException {
						public RecExConditionalNoTargetException(String expression, int start, int end) {
							super("Conditional reference missing preceding group at:", withContextRange(expression, start, end));
						}
					}
					public static class RecExDoubleConditionalException extends RecExReplacementCompilerException {
						public RecExDoubleConditionalException(String expression, int start, int end) {
							super("Consecutive conditional references without intermediate group at:", withContextRange(expression, start, end));
						}
					}
					public static class RecExConditionalInvalidTargetException extends RecExReplacementCompilerException {
						public RecExConditionalInvalidTargetException(String expression, int start, int end) {
							super("Invalid target for conditional reference at:", withContextRange(expression, start, end));
						}
					}
				public static abstract class RecExReferenceException extends RecExCompilerException {
					protected RecExReferenceException(String message, String context) {super(message, context);}
				}
					public static class RecExIncompleteReferenceException extends RecExReferenceException {
						protected RecExIncompleteReferenceException(String expression, int start, int end) {
							super("Incomplete reference at:", withContextPointerRange(expression, end, start, end));
						}
					}
					public static class RecExUnclosedReferenceNameException extends RecExReferenceException {
						protected RecExUnclosedReferenceNameException(String expression, int start, int end) {
							super("Unclosed reference name starting at:", withContextPointerRange(expression, end, start, end));
						}
					}
					public static class RecExInvalidCharacterInReferenceNameException extends RecExReferenceException {
						protected RecExInvalidCharacterInReferenceNameException(String expression, int start, int end) {
							super("Invalid character in reference name at:", withContextPointerRange(expression, end, start, end));
						}
					}
					public static class RecExMissingReferenceNameException extends RecExReferenceException {
						protected RecExMissingReferenceNameException(String expression, int start, int end) {
							super("Missing reference name at:", withContextRange(expression, start, end));
						}
					}
					public static class RecExMissingReferenceTerminatorException extends RecExReferenceException {
						protected RecExMissingReferenceTerminatorException(String expression, int start, int end) {
							super("Missing ';' reference terminator at:", withContextPointerRange(expression, end, start, end));
						}
					}
					public static class RecExInvalidReferenceNumberException extends RecExReferenceException {
						protected RecExInvalidReferenceNumberException(String expression, int start, int end) {
							super("Invalid character in reference number at:", withContextPointerRange(expression, end, start, end));
						}
					}
					public static class RecExMissingReferenceNumberException extends RecExReferenceException {
						protected RecExMissingReferenceNumberException(String expression, int start, int end) {
							super("Missing reference number at:", withContextRange(expression, start, end));
						}
					}
					public static class RecExReferenceNumberOverflowException extends RecExReferenceException {
						protected RecExReferenceNumberOverflowException(String expression, int start, int end) {
							super("Reference number integer overflow at:", withContextRange(expression, start, end));
						}
					}
					public static class RecExUnknownCaptureGroupException extends RecExReferenceException {
						protected RecExUnknownCaptureGroupException(String expression, int start, int end) {
							super("Unknown capture group referenced at:", withContextRange(expression, start, end));
						}
					}
				public static abstract class RecExGroupException extends RecExCompilerException {
					protected RecExGroupException(String message, String context) {super(message, context);}
				}
					public static class RecExUnopenedGroupException extends RecExGroupException {
						protected RecExUnopenedGroupException(String expression, int pointer) {
							super("Unopened closing parenthesis at:", withContextPointer(expression, pointer));
						}
					}
					public static class RecExUnclosedGroupException extends RecExGroupException {
						protected RecExUnclosedGroupException(String expression, int start, int pointer) {
							super("Unclosed opening parenthesis at:", withContextPointerRange(expression, pointer, start, pointer));
						}
					}
					public static class RecExUnclosedGroupNameException extends RecExGroupException {
						protected RecExUnclosedGroupNameException(String expression, int start, int end) {
							super("Unclosed group name starting at:", withContextPointerRange(expression, end, start, end));
						}
					}
					public static class RecExInvalidCharacterInGroupNameException extends RecExGroupException {
						protected RecExInvalidCharacterInGroupNameException(String expression, int start, int end) {
							super("Invalid character in group name at:", withContextPointerRange(expression, end, start, end));
						}
					}
					public static class RecExBlankGroupNameException extends RecExGroupException {
						protected RecExBlankGroupNameException(String expression, int start, int end) {
							super("Blank group name at:", withContextRange(expression, start, end));
						}
					}
					public static class RecExMissingGroupSettingTerminatorException extends RecExGroupException {
						protected RecExMissingGroupSettingTerminatorException(String expression, int start, int end) {
							super("Missing ':' or ';' group setting terminator at:", withContextPointerRange(expression, end, start, end));
						}
					}
					public static class RecExDuplicateGroupException extends RecExGroupException {
						protected RecExDuplicateGroupException(String expression, int[] other, int start, int end) {
							super("Duplicate group name defined at:", withContextRangeRange(expression, other[0], other[1], start, end));
						}
					}
				public static abstract class RecExEscapeException extends RecExCompilerException {
					protected RecExEscapeException(String message, String context) {super(message, context);}
				}
					public static class RecExIncompleteEscapeSequenceException extends RecExEscapeException {
						protected RecExIncompleteEscapeSequenceException(String expression, int pointer) {
							super("Incomplete escape sequence at:", withContextPointer(expression, pointer));
						}
					}
					public static class RecExInvalidEscapeSequenceException extends RecExEscapeException {
						protected RecExInvalidEscapeSequenceException(String expression, int pointer) {
							super("Invalid escape sequence at:", withContextPointer(expression, pointer));
						}
					}
			public static abstract class RecExRuntimeException extends RecExException {
				protected RecExRuntimeException(String message) {super(message);}
			}
				public static class RecExRecursionDepthExceededException extends RecExRuntimeException {
					protected RecExRecursionDepthExceededException() {super("Maximum recursion depth exceeded.");}
				}
				public static class RecExStepLimitExceededException extends RecExRuntimeException {
					protected RecExStepLimitExceededException() {super("Maximum step limit exceeded.");}
				}
				public static class RecExTimeoutExceededException extends RecExRuntimeException {
					protected RecExTimeoutExceededException() {super("Match execution timeout exceeded.");}
				}
				public static class RecExZeroWidthQuantifierLoopException extends RecExRuntimeException {
					protected RecExZeroWidthQuantifierLoopException() {super("Infinite loop prevented: quantifier iteration consumed no input.");}
				}
				public static class RecExUnknownGroupException extends RecExRuntimeException {
					protected RecExUnknownGroupException(Object name) {super("Unknown capture group referenced: " + (name instanceof String s ? "<" + s + ">" : name + ";"));}
				}
}