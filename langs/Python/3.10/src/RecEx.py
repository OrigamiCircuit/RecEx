"""Provides the public API for recursive expressions (RecEx), a recursive
pattern-matching engine for defining, compiling, and evaluating complex
expressions.

This module contains the entry point and associated types for compiling
expressions, configuring patterns, performing matches, and inspecting match
results.
"""

from __future__ import annotations
from abc import ABC, abstractmethod
from collections.abc import Callable, Iterable, Iterator
from dataclasses import dataclass
from typing import Any
import time
import unicodedata

# RecEx - Recursive Expression Pattern Syntax Reference
 # 
 # =================================== Compiling a Pattern ===================================
  # 
  # A pattern can be compiled using recex.compile() or by directly creating a new recex.Pattern.
  # The compile functions are shorthand for the corresponding Pattern constructors.
  # 
  # pattern = recex.compile(expression)
  # pattern = recex.compile(expression, flags)
  # 
  # pattern = recex.Pattern(expression)
  # pattern = recex.Pattern(expression, flags)
  # 
 # ==================================== Supplying Functions ==================================
  # 
  # Custom functions (hooks) are registered on a compiled Pattern instance using put_func():
  # 
  # pattern.put_func(0, lambda context: ...)
  # pattern.put_func("my_func", lambda context: ...)
  # 
  # Both numeric indices (referenced as %0;, %1;) and string names (referenced as %<my_func>;)
  # are supported. Functions are validated and frozen on the first match execution; calling
  # put_func() afterward raises a RecExPatternFrozenException.
  # 
 # ====================================== Default Flags ======================================
  # 
  # The default flags are C and U. All other flags are disabled.
  # 
  # Uppercase flag letters enable a flag, while lowercase letters disable it.
  # Flags can be combined, and groups can override inherited flags locally.
  # 
  # Flag Letters
  # 
  # I / i	case-insensitive matching.
  # M / m	multiline mode, allowing ^ and $ to match line boundaries.
  # S / s	dot-all mode, allowing . to match line terminators.
  # U / u	Unicode-aware character classes and whitespace handling.
  # X / x	free-spacing mode and comments.
  # C / c	automatic capturing of ordinary groups.
  # L / l	makes quantifiers lazy by default.
  # R / r	automatically calls a subroutine immediately after its definition.
  # 
 # ================================ Literals and Simple Atoms ================================
  # 
  # Ordinary characters match themselves.
  # The dot (.) matches any character except a line terminator by default. With S enabled,
  # it also matches line terminators.
  # The caret (^) matches the beginning of the input, or a line beginning when M is enabled.
  # The dollar sign ($) matches the end of the input, or a line ending when M is enabled.
  # The vertical bar (|) separates alternatives.
  # Parentheses define groups, and square brackets define character classes.
  # 
 # ==================================== Character Classes ====================================
  # 
  # Square brackets define a character class and match one character from the specified set.
  # A leading caret negates the class.
  # 
  # [abc] matches a, b, or c.
  # [a-z] matches characters from a through z.
  # [^abc] matches any character except a, b, or c.
  # 
  # A hyphen defines a range between two literal characters. The range must be ascending
  # and cannot have identical endpoints. A hyphen at the beginning or end of a character
  # class is not treated as a literal hyphen and must be escaped.
  # 
  # [\\-abc] includes a literal hyphen.
  # [abc\\-] includes a literal hyphen.
  # 
  # Character classes can contain supported escape sequences. Range endpoints must be
  # literal characters.
  # 
 # ===================================== Escape Sequences ====================================
  # 
  # \\d matches a digit.
  # \\D matches a non-digit.
  # \\w matches a word character.
  # \\W matches a non-word character.
  # \\s matches whitespace.
  # \\S matches non-whitespace.
  # \\v matches vertical whitespace.
  # \\V matches non-vertical whitespace.
  # \\h matches horizontal whitespace.
  # \\H matches non-horizontal whitespace.
  # 
  # \\n matches a line feed.
  # \\r matches a carriage return.
  # \\t matches a tab.
  # \\f matches a form feed.
  # \\0 matches a null character.
  # \\\\ matches a literal backslash.
  # 
  # \\b matches a word boundary.
  # \\B matches a non-word boundary.
  # 
  # \\a matches a non-strict absolute start.
  # \\A matches a strict absolute start.
  # \\z matches a non-strict absolute end.
  # \\Z matches a strict absolute end.
  # 
  # The uppercase A and Z forms are strict and require the actual beginning or end of
  # the input. The lowercase a and z forms also permit vertical whitespace between the
  # current position and the corresponding absolute boundary.
  # 
  # The following characters can be escaped to match them literally:
  # [ ] ( ) { } @ & ^ $ | ? + * - ~ .
  # 
  # A space and # can also be escaped to match them literally, including when X is enabled.
  # 
 # ======================================= Quantifiers =======================================
  # 
  # Quantifiers apply to the immediately preceding expression.
  # 
  # ? matches zero or one occurrence.
  # * matches zero or more occurrences.
  # + matches one or more occurrences.
  # {...} specifies explicit repetition counts or ranges.
  # 
  # Quantifiers are greedy by default. The L flag makes them lazy by default.
  # A quantifier can be followed by + to force greedy matching, ? to force lazy matching,
  # or ~ to make it possessive. Possessive quantifiers are always greedy and prevent
  # backtracking into the quantified expression.
  # 
  # Explicit Quantifiers
  # 
  # Explicit quantifiers use commas to separate individual repetition counts or ranges.
  # A hyphen separates the endpoints of a range.
  # 
  # {3} specifies exactly three repetitions.
  # {1,3,5} specifies one, three, or five repetitions.
  # {2-5} specifies between two and five repetitions, inclusive.
  # {-5} specifies a range with no lower bound and an upper bound of five.
  # {3-} specifies a range with a lower bound of three and no upper bound.
  # {1,3-5,8} specifies one, three through five, or eight repetitions.
  # 
  # ⚠ Commas separate individual entries; they do not separate the endpoints of a range. ⚠
  # Empty entries are invalid. Ranges must be defined, ascending, and non-overlapping.
  # A range cannot have identical endpoints.
  # 
 # =============================== Zero-Width Quantifier Loops ===============================
  # 
  # A repeated expression must make progress through the input whenever it succeeds.
  # If a quantifier attempts another repetition and the expression succeeds without
  # consuming any input, a runtime zero-width quantifier loop exception is thrown.
  # 
  # This does not mean that a quantifier cannot match zero repetitions. For example,
  # a* can successfully match an empty string. The exception occurs when an actual
  # repetition succeeds with zero width, leaving the engine unable to advance.
  # 
  # This can also happen through an alternation. An expression may have one alternative
  # that consumes input and another that succeeds without consuming anything. If the
  # zero-width alternative is selected during repetition, it can cause the runtime
  # exception. Ensure that successful iterations consume input if the loop is expected
  # to complete normally.
  # 
 # ======================================= Alternation =======================================
  # 
  # The vertical bar (|) separates alternatives.
  # Alternatives are attempted from left to right.
  # 
 # ========================================== Groups =========================================
  # 
  # Ordinary parentheses define a group. Whether the group captures by default depends
  # on the C flag.
  # 
  # Explicit group settings use the following order:
  # 
  # (?[@][^][flags][behavior][<name>][:|;]expression)
  # 
  # The question mark begins the explicit group-settings form.
  # The optional @ defines the group as a subroutine.
  # The optional ^ creates a new frame.
  # Flags override inherited flags for the group.
  # A behavior operator specifies special group behavior.
  # A name must be enclosed in angle brackets.
  # The colon or semicolon terminates the settings and is required.
  # 
  # The colon (:) explicitly makes the group non-capturing.
  # The semicolon (;) explicitly makes the group capturing.
  # Without explicit settings, the C flag determines whether an ordinary group captures.
  # 
  # Group names must be enclosed in angle brackets:
  # 
  # (?<name>:expression)
  # (?<name>;expression)
  # 
  # The @ setting defines a subroutine:
  # 
  # (?@<name>:expression)
  # 
  # A subroutine can be called using @<name> or its numeric reference.
  # When R is enabled for the definition, the subroutine is automatically called immediately
  # after its definition.
  # 
  # The ^ setting creates a new frame:
  # 
  # (?^:expression)
  # 
  # Frames provide an execution scope that can distinguish captures made during different
  # subroutine or group invocations. Frame-filtered back-references use this information
  # to select captures associated with a particular calling context.
  # 
  # Group Behaviors
  # 
  # ~ makes the group atomic.
  # >= creates a positive lookahead.
  # >! creates a negative lookahead.
  # <= creates a positive lookbehind.
  # <! creates a negative lookbehind.
  # 
 # ======================================== References =======================================
  # 
  # There are three reference operators:
  # 
  # % calls a function.
  # @ calls a subroutine.
  # & references a captured group.
  # 
  # Numeric references use a terminating semicolon:
  # 
  # %0; calls function zero.
  # @0; calls subroutine zero.
  # &0; references capture group zero.
  # 
  # Named references use angle brackets:
  # 
  # @<name> calls a named subroutine.
  # &<name> references a named capture group.
  # %<name> calls a named function.
  # 
  # ------------------------------------- Back-References -------------------------------------
  # 
  # A back-reference can select a particular capture occurrence using square brackets.
  # The default index is -1, which selects the most recent capture. (this is to simulate regex behavior of only capturing last occurrence)
  # 
  # &<name> references the most recent capture.
  # &<name>[0] references the first capture.
  # &<name>[1] references the second capture.
  # &<name>[-1] references the most recent capture.
  # 
  # Positive indices count from the beginning of the capture history.
  # Negative indices count backward from the end.
  # 
  # ------------------------------ Frame-Filtered Back-References -----------------------------
  # 
  # One or more carets can be placed immediately after the & operator to filter captures
  # by frame scope.
  # 
  # &^<name>
  # &^^<name>
  # &^0;
  # &^^0;
  # 
  # These carets do not create frames. Without carets (&<name>), a back-reference searches
  # across all frames. One caret (&^) filters to the current active frame, two carets (&^^)
  # filter to the parent frame, and additional carets continue upward through the frame
  # ancestry.
  # 
  # The optional capture index still applies. The engine searches the capture history
  # from the specified index in the appropriate direction until it finds a capture
  # associated with the selected frame.
  # ⚠ If the required frame or matching capture does not exist, the back-reference fails. ⚠
  # 
 # ================================ Free-Spacing and Comments ================================
  # 
  # The X flag enables free-spacing mode.
  # Outside character classes, ordinary spaces, tabs, carriage returns, and line feeds
  # are ignored.
  # The # character begins a comment that continues until the next line feed or the
  # end of the expression.
  # Escaped spaces and escaped # characters remain literal characters.
  # 
 # ====================================== Safety Limits ======================================
  # 
  # Patterns support execution limits through the Pattern configuration methods.
  # 
  # set_max_steps(int) sets the maximum number of engine steps allowed per match attempt.
  # set_timeout(int) sets the maximum execution time in nanoseconds.
  # set_max_depth(int) sets the maximum recursion depth.
  # 
  # A limit of zero or less disables that limit.
  # Exceeding a configured limit causes the corresponding runtime exception.

# region Static Pattern Creation & Pattern Matching & Searching Shorthands
# region Pattern Compilation
def compile(expression: str, flags: str = "") -> Pattern:
    """Compiles an expression into a reusable pattern using the specified flags.

    The default flags are C (automatic capturing) and U (Unicode mode).
    All other flags are disabled.

    Uppercase flag characters enable their corresponding flags, while
    lowercase characters disable them. Flags not specified retain their default state.

    Args:
        expression: The expression to compile.
        flags: The flags to apply during compilation.

    Returns:
        The compiled pattern.

    Raises:
        RecExPatternCompilerException: If the expression contains invalid syntax or references.
        RecExInvalidFlagException: If the flags string contains an unrecognized flag character.
    """
    return Pattern(expression, flags)
# endregion
# region Replacement Compilation
def compile_replacement(expression: str) -> Replacement:
    """Compiles a replacement expression into a reusable replacement.

    Args:
        expression: The replacement expression to compile.

    Returns:
        The compiled replacement.
    """
    return Replacement(expression)
# endregion
# region Looking At
def looking_at(expression: str, string: str, start: int = 0, read: bool = True) -> bool:
    """Attempts to match an expression at the specified position and direction.

    Args:
        expression: The expression to match.
        string: The input string to match against.
        start: The position at which matching begins.
        read: True to read forward; False to read backward.

    Returns:
        True if the expression matches at the specified position; False otherwise.
    """
    return compile(expression).looking_at(string, start, read)
# endregion
# region Matches
def matches(expression: str, string: str, read: bool = True) -> bool:
    """Tests whether the entire input string matches the expression in the specified direction.

    Args:
        expression: The expression to match.
        string: The input string to match against.
        read: True to read forward; False to read backward.

    Returns:
        True if the entire input string matches; False otherwise.
    """
    return compile(expression).matches(string, read)
# endregion
# region Search
def search(expression: str, string: str, start: int = 0, read: bool = True) -> bool:
    """Searches the input string for the first occurrence of the expression.

    Args:
        expression: The expression to search for.
        string: The input string to search.
        start: The position at which searching begins.
        read: True to read forward; False to read backward.

    Returns:
        True if a match is found; False otherwise.
    """
    return compile(expression).search(string, start, read)
# endregion
# region Match
def match(expression: str, string: str, start: int = 0, read: bool = True) -> MatchResult | None:
    """Attempts to match the expression at the specified position and direction.

    Args:
        expression: The expression to match.
        string: The input string to match against.
        start: The position at which matching begins.
        read: True to read forward; False to read backward.

    Returns:
        The match result, or None if no match is found.
    """
    return compile(expression).match(string, start, read)
# endregion
# region Full Match
def full_match(expression: str, string: str, read: bool = True) -> MatchResult | None:
    """Attempts to match the expression against the entire input string.

    Args:
        expression: The expression to match.
        string: The input string to match against.
        read: True to read forward; False to read backward.

    Returns:
        The match result, or None if the entire input string does not match.
    """
    return compile(expression).full_match(string, read)
# endregion
# region Find
def find(expression: str, string: str, start: int = 0, read: bool = True) -> MatchResult | None:
    """Finds the first occurrence of the expression in the input string.

    Args:
        expression: The expression to find.
        string: The input string to search.
        start: The position at which searching begins.
        read: True to read forward; False to read backward.

    Returns:
        The match result, or None if no match is found.
    """
    return compile(expression).find(string, start, read)
# endregion
# region Count
def count(expression: str, string: str, start: int = 0, read: bool = True) -> int:
    """Counts the non-overlapping occurrences of the expression in the input string.

    Args:
        expression: The expression to count.
        string: The input string to search.
        start: The position at which searching begins.
        read: True to read forward; False to read backward.

    Returns:
        The number of matches found.
    """
    return compile(expression).count(string, start, read)
# endregion
# region Count Overlapping
def count_overlapping(expression: str, string: str, start: int = 0, read: bool = True) -> int:
    """Counts all occurrences of the expression, including overlapping matches.

    Args:
        expression: The expression to count.
        string: The input string to search.
        start: The position at which searching begins.
        read: True to read forward; False to read backward.

    Returns:
        The number of matches found.
    """
    return compile(expression).count_overlapping(string, start, read)
# endregion
# region Before
def before(expression: str, string: str, start: int = 0, read: bool = True) -> str | None:
    """Returns the portion of the input string before the first match of the expression.

    Args:
        expression: The expression to search for.
        string: The input string to search.
        start: The position at which searching begins.
        read: True to read forward; False to read backward.

    Returns:
        The portion of the input string preceding the match, or None if no match is found.
    """
    return compile(expression).before(string, start, read)
# endregion
# region After
def after(expression: str, string: str, start: int = 0, read: bool = True) -> str | None:
    """Returns the portion of the input string after the first match of the expression.

    Args:
        expression: The expression to search for.
        string: The input string to search.
        start: The position at which searching begins.
        read: True to read forward; False to read backward.

    Returns:
        The portion of the input string following the match, or None if no match is found.
    """
    return compile(expression).after(string, start, read)
# endregion
# region Find Iterator
def find_iterator(expression: str, string: str, start: int = 0, limit: int = 0, read: bool = True) -> Pattern.FindIterator:
    """Creates an iterator over the non-overlapping matches of the expression.

    Args:
        expression: The expression to find.
        string: The input string to search.
        start: The position at which searching begins.
        limit: The maximum number of matches to return.
        read: True to read forward; False to read backward.

    Returns:
        An iterator over the matches.
    """
    return compile(expression).find_iterator(string, start, limit, read)
# endregion
# region Find All
def find_all(expression: str, string: str, start: int = 0, limit: int = 0, read: bool = True) -> list[MatchResult]:
    """Finds all non-overlapping occurrences of the expression in the input string.

    Args:
        expression: The expression to find.
        string: The input string to search.
        start: The position at which searching begins.
        limit: The maximum number of matches to return.
        read: True to read forward; False to read backward.

    Returns:
        A list containing the match results.
    """
    return compile(expression).find_all(string, start, limit, read)
# endregion
# region Overlapping Find Iterator
def overlapping_find_iterator(expression: str, string: str, start: int = 0, limit: int = 0, read: bool = True) -> Pattern.OverlappingFindIterator:
    """Creates an iterator over all matches, including overlapping matches.

    Args:
        expression: The expression to find.
        string: The input string to search.
        start: The position at which searching begins.
        limit: The maximum number of matches to return.
        read: True to read forward; False to read backward.

    Returns:
        An iterator over the matches.
    """
    return compile(expression).overlapping_find_iterator(string, start, limit, read)
# endregion
# region Find All Overlapping
def find_all_overlapping(expression: str, string: str, start: int = 0, limit: int = 0, read: bool = True) -> list[MatchResult]:
    """Finds all occurrences of the expression, including overlapping matches.

    Args:
        expression: The expression to find.
        string: The input string to search.
        start: The position at which searching begins.
        limit: The maximum number of matches to return.
        read: True to read forward; False to read backward.

    Returns:
        A list containing the match results.
    """
    return compile(expression).find_all_overlapping(string, start, limit, read)
# endregion
# region Split Iterator
def split_iterator(expression: str, string: str, start: int = 0, limit: int = 0, read: bool = True) -> Pattern.SplitIterator:
    """Creates an iterator over the portions of the input string separated by matches.

    Args:
        expression: The delimiter expression.
        string: The input string to split.
        start: The position at which splitting begins.
        limit: The maximum number of portions to return.
        read: True to read forward; False to read backward.

    Returns:
        An iterator over the resulting portions.
    """
    return compile(expression).split_iterator(string, start, limit, read)
# endregion
# region Split
def split(expression: str, string: str, start: int = 0, limit: int = 0, read: bool = True) -> list[str]:
    """Splits the input string at matches of the expression.

    Args:
        expression: The delimiter expression.
        string: The input string to split.
        start: The position at which splitting begins.
        limit: The maximum number of portions to return.
        read: True to read forward; False to read backward.

    Returns:
        A list containing the resulting portions.
    """
    return compile(expression).split(string, start, limit, read)
# endregion
# region Token Iterator
def token_iterator(expression: str, string: str, start: int = 0, limit: int = 0, read: bool = True) -> Pattern.TokenIterator:
    """Creates an iterator over the tokens produced by the expression.

    Args:
        expression: The token expression.
        string: The input string to tokenize.
        start: The position at which tokenization begins.
        limit: The maximum number of tokens to return.
        read: True to read forward; False to read backward.

    Returns:
        An iterator over the tokens.
    """
    return compile(expression).token_iterator(string, start, limit, read)
# endregion
# region Tokenize
def tokenize(expression: str, string: str, start: int = 0, limit: int = 0, read: bool = True) -> list[Pattern.Token]:
    """Tokenizes the input string using the expression.

    Args:
        expression: The token expression.
        string: The input string to tokenize.
        start: The position at which tokenization begins.
        limit: The maximum number of tokens to return.
        read: True to read forward; False to read backward.

    Returns:
        A list containing the resulting tokens.
    """
    return compile(expression).tokenize(string, start, limit, read)
# endregion
# region Replace
def replace(expression: str, string: str, replacement: Callable[[MatchResult], str] | Replacement | str, start: int = 0, limit: int = 0, read: bool = True) -> str:
    """Replaces matches of the expression using a function, compiled Replacement, or template string.

    Args:
        expression: The expression to match.
        string: The input string to process.
        replacement: A callable receiving each MatchResult, a compiled Replacement, or a replacement expression string.
        start: The position at which searching begins.
        limit: The maximum number of matches to replace.
        read: True to read forward; False to read backward.

    Returns:
        The resulting string.
    """
    return compile(expression).replace(string, replacement, start, limit, read)
# endregion
# endregion
# region Constants
VALID_NAME_CHARS: str = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789_-"
ERROR_CONTEXT_WIDTH: int = 5
# endregion
# region Compatibility and Tooling
def _equals_ignore_case(a: str, b: str) -> bool:
    if a == b: return True
    a_lower: str = a.lower()
    a_upper: str = a.upper()
    b_lower: str = b.lower()
    b_upper: str = b.upper()
    return a_lower == b_lower or a_upper == b_upper
class _CompileContext(ABC):
    def __init__(self, expression: str) -> None:
        self.expression: str = expression
        self.last: str | None = None
        self.pos: int = 0
    def in_range(self) -> bool:
        return self.pos < len(self.expression)
    def read(self, chars: str | None = None, error: BaseException | None = None) -> str | None:
        if not self.in_range():
            if error is None:
                return None
            raise error
        self.last = self.expression[self.pos]
        if chars is not None and self.last not in chars:
            return None
        self.pos += 1
        return self.last
    def match(self, chars: str | None = None, error: BaseException | None = None) -> bool:
        return self.read(chars, error) is not None
    def read_while(self, chars: str) -> str:
        buffer: list[str] = []
        while self.in_range():
            if self.match(chars):
                assert self.last is not None
                buffer.append(self.last)
            else:
                break
        return "".join(buffer)
    def match_seq(self, seq: str) -> bool:
        if self.expression.startswith(seq, self.pos):
            self.pos += len(seq)
            return True
        return False
    def assert_length(self, error: BaseException) -> None:
        if not self.in_range():
            raise error
    def assert_char(self, chars: str, error: BaseException) -> None:
        if not self.match(chars):
            raise error
class _PatternCompiler:
    class _PatternCompileContext(_CompileContext):
        def __init__(self, expression: str) -> None:
            super().__init__(expression)
            self.functions: dict[Any, Callable[[MatchContext], str | None]] = {}
            self.subroutines: dict[Any, _Expression] = {}
            self.captures: dict[Any, _Group | None] = {0: None}
            self.groups: dict[Any, tuple[int, int] | None] = {}
            self.functions_referenced: dict[Any, RecExUnknownFunctionException] = {}
            self.subroutines_referenced: dict[Any, RecExUnknownSubroutineException] = {}
            self.captures_referenced: dict[Any, RecExUnknownCaptureGroupException] = {}
            self.counter: int = 1
        def get_match_context_from(self) -> MatchContext:
            return MatchContext(self.subroutines, self.captures, self.functions)
        def validate_function_references(self) -> None:
            for key, error in self.functions_referenced.items():
                if key not in self.functions:
                    raise error
        def validate_subroutine_references(self) -> None:
            for key, error in self.subroutines_referenced.items():
                if key not in self.subroutines:
                    raise error
        def validate_capture_references(self) -> None:
            for key, error in self.captures_referenced.items():
                if key not in self.captures:
                    raise error
        def put_func(self, name: Any, function: Callable[[MatchContext], str | None]) -> None:
            self.functions[name] = function
    @classmethod
    def compile(cls, context: _PatternCompileContext, flags: _Flags, is_root: bool, is_capturing: bool, is_frame: bool, this_frame: Frame, this_caller: Frame | None) -> _Group:
        alts: list[_Group] = []
        exps: list[_Expression] = []
        is_alt_static: bool = not is_capturing
        is_group_static: bool = True
        while context.in_range():
            match context.read():
                case '^': exps.append(_StartAnchor())
                case '$': exps.append(_EndAnchor())
                case '.': exps.append(_Dot())
                case '\\': exps.append(cls._assert_escape(cls._get_escape(context.read(error=RecExIncompleteEscapeSequenceException(context.expression, context.pos))), RecExInvalidEscapeSequenceException(context.expression, context.pos - 1)))
                case ']': raise RecExUnopenedClassException(context.expression, context.pos - 1)
                case '}': raise RecExUnopenedExplicitQuantifierException(context.expression, context.pos - 1)
                case '<': raise RecExInvalidNameStartException(context.expression, context.pos - 1)
                case '>': raise RecExUnopenedNameException(context.expression, context.pos - 1)
                case '|':
                    alts.append(_Group(exps, flags, False, False, False, is_alt_static, this_frame, this_caller))
                    exps = []
                    is_group_static = False
                    is_alt_static = not is_capturing
                case '[':
                    class_start: int = context.pos - 1
                    range_start: int = context.pos
                    last_start: int = context.pos
                    invert: bool = context.match("^")
                    push: _Expression | None = None
                    open_range: _CharacterRange | None = None
                    char_set: list[_Expression] = []
                    while True:
                        match context.read(error=RecExUnclosedClassException(context.expression, class_start, context.pos)):
                            case ']':
                                if open_range is not None: raise RecExUnfinishedClassRangeException(context.expression, context.pos - 1)
                                break
                            case '-':
                                if open_range is not None: raise RecExDoubleClassRangeOperatorException(context.expression, range_start, context.pos - 1)
                                last = cls._assert_look_back(char_set, RecExUnstartedClassRangeException(context.expression, context.pos - 1))
                                if isinstance(last, _CharacterRange): raise RecExDoubleClassRangeOperatorException(context.expression, range_start, context.pos - 1)
                                if not isinstance(last, _Literal): raise RecExClassInvalidRangeStartException(context.expression, last_start, context.pos - 2)
                                range_start = last_start
                                start: str = last.get_value()
                                char_set.pop()
                                push = open_range = _CharacterRange(start)
                                char_set.append(push)
                                continue
                            case '\\':
                                last_start = context.pos - 1
                                push = cls._assert_escape(cls._get_escape(context.read(error=RecExIncompleteEscapeSequenceException(context.expression, context.pos))), RecExInvalidEscapeSequenceException(context.expression, context.pos - 1))
                            case _:
                                assert context.last is not None
                                last_start = context.pos - 1
                                push = _Literal(context.last)
                        if open_range is None: char_set.append(push)
                        else:
                            if not isinstance(push, _Literal): raise RecExClassInvalidRangeFinishException(context.expression, last_start, context.pos - 1)
                            end: str = push.get_value()
                            if open_range.start == end: raise RecExZeroLengthClassRangeException(context.expression, range_start, context.pos)
                            if open_range.start > end: raise RecExDescendingClassRangeException(context.expression, range_start, context.pos)
                            open_range.finish(end)
                            open_range = None
                    if not char_set: raise RecExBlankClassException(context.expression, class_start, context.pos)
                    exps.append(_CharacterClass(char_set, invert))
                case '{' | '?' | '+' | '*':
                    is_alt_static = False
                    quantifier_start: int = context.pos - 1
                    c: str | None = context.last
                    last = cls._assert_look_back(exps, RecExQuantifierNoTargetException(context.expression, quantifier_start))
                    if isinstance(last, _SubroutineDefinition): raise RecExQuantifiedSubroutineDefinitionException(context.expression, quantifier_start)
                    if isinstance(last, _ZeroWidth): raise RecExQuantifiedZeroWidthTargetException(context.expression, quantifier_start)
                    if isinstance(last, _Quantifier): raise RecExDoubleQuantifierException(context.expression, quantifier_start)
                    greedy: bool = flags.flagged("l")  # checks for L/l flag to be off (l means off, L means on)
                    possessive: bool = False
                    exp: _Expression | None = None
                    ranges: list[_RangeElement] | None = None
                    if c == '{':
                        ranges = []
                        start_pos: int = context.pos
                        content: str = context.read_while("0123456789,-")
                        context.assert_length(RecExUnclosedExplicitQuantifierException(context.expression, quantifier_start, context.pos))
                        context.assert_char("}", RecExInvalidCharacterInExplicitQuantifierException(context.expression, quantifier_start, context.pos))
                        if not content: raise RecExBlankExplicitQuantifierException(context.expression, quantifier_start, context.pos)
                        values: list[str] = content.split(",")
                        relative_pos: int = start_pos
                        for value in values:
                            if not value: raise RecExEmptyExplicitQuantifierItemException(context.expression, relative_pos)
                            parts: list[str] = value.split("-")
                            element: _RangeElement
                            start: int
                            end: int
                            if len(parts) > 2: raise RecExDoubleExplicitQuantifierRangeOperatorException(context.expression, relative_pos, relative_pos + len(value))
                            if len(parts) == 1:
                                start = end = int(parts[0])
                                if start > 2_147_483_647: raise RecExExplicitQuantifierCountOverflowException(context.expression, relative_pos, relative_pos + len(parts[0]))
                                element = _RangeValue(start, relative_pos, len(value))
                            else:
                                start = -1 if not parts[0] else int(parts[0])
                                if start > 2_147_483_647: raise RecExExplicitQuantifierRangeStartOverflowException(context.expression, relative_pos, relative_pos + len(parts[0]))
                                end = -1 if not parts[1] else int(parts[1])
                                if end > 2_147_483_647: raise RecExExplicitQuantifierRangeEndOverflowException(context.expression, relative_pos + len(parts[0]) + 1, relative_pos + len(parts[0]) + 1 + len(parts[1]))
                                if start == -1 and end == -1: raise RecExUndefinedExplicitQuantifierRangeException(context.expression, relative_pos)
                                if start == end: raise RecExZeroLengthExplicitQuantifierRangeException(context.expression, relative_pos, relative_pos + len(value))
                                if end != -1 and start > end: raise RecExDescendingExplicitQuantifierRangeException(context.expression, relative_pos, relative_pos + len(value))
                                element = _RangeInterval(start, end, relative_pos, len(value))
                            for rng in ranges:
                                if rng.overlaps(start, end): raise RecExOverlappingExplicitQuantifierRangeException(context.expression, relative_pos, relative_pos + len(value), rng.get_pos(), rng.get_pos() + rng.get_len())
                            ranges.append(element)
                            relative_pos += len(value) + 1  # +1 to account for the ,
                    match context.read("~+?"):
                        case '~': greedy = possessive = True
                        case '+': greedy = True
                        case '?': greedy = False
                    match c:
                        case '?': exp = _QuestionQuantifier(exps.pop(), greedy)
                        case '*': exp = _StarQuantifier(exps.pop(), greedy)
                        case '+': exp = _PlusQuantifier(exps.pop(), greedy)
                        case '{': exp = _ExplicitQuantifier(exps.pop(), greedy, ranges)
                    if possessive: exp = _AtomicGroup(exp)
                    exps.append(exp)
                case '%' | '@' | '&':
                    is_alt_static = False
                    ref_type: str = context.last
                    idx: int = -1
                    reference_start: int = context.pos - 1
                    name: Any = None
                    frame_depth: int = len(context.read_while("^")) if ref_type == '&' else 0
                    if context.match("<", RecExIncompleteReferenceException(context.expression, reference_start, context.pos)):
                        name_start: int = context.pos - 1
                        name = context.read_while(VALID_NAME_CHARS)
                        context.assert_length(RecExUnclosedReferenceNameException(context.expression, name_start, context.pos))
                        context.assert_char(">", RecExInvalidCharacterInReferenceNameException(context.expression, name_start, context.pos))
                        if not name.strip(): raise RecExMissingReferenceNameException(context.expression, name_start, context.pos)
                    else:
                        name = context.read_while("0123456789")
                        context.assert_length(RecExMissingReferenceTerminatorException(context.expression, reference_start, context.pos))
                        context.assert_char(";", RecExInvalidReferenceNumberException(context.expression, reference_start, context.pos))
                        if not name: raise RecExMissingReferenceNumberException(context.expression, reference_start, context.pos)
                        name = int(name)
                        if name > 2_147_483_647: raise RecExReferenceNumberOverflowException(context.expression, reference_start + 1, context.pos - 1)
                    match ref_type:
                        case '%':
                            if name not in context.functions_referenced: context.functions_referenced[name] = RecExUnknownFunctionException(context.expression, reference_start, context.pos)
                            exps.append(_FunctionCall(name))
                        case '@':
                            if name not in context.subroutines and name not in context.subroutines_referenced: context.subroutines_referenced[name] = RecExUnknownSubroutineException(context.expression, reference_start, context.pos)
                            exps.append(_SubroutineCall(name))
                        case '&':
                            if name not in context.captures and name not in context.captures_referenced: context.captures_referenced[name] = RecExUnknownCaptureGroupException(context.expression, reference_start, context.pos)
                            if context.match("["):
                                index_start: int = context.pos - 1
                                reversed_idx: bool = context.match("-")
                                index: str = context.read_while("0123456789")
                                context.assert_length(RecExUnclosedBackReferenceIndexException(context.expression, index_start, context.pos))
                                context.assert_char("]", RecExInvalidCharacterInBackReferenceIndexException(context.expression, index_start, context.pos))
                                if not index: raise RecExMissingBackReferenceIndexException(context.expression, index_start, context.pos - 1)
                                idx = int(index)
                                if idx > 2_147_483_647: raise RecExBackReferenceIndexOverflowException(context.expression, index_start + 1, context.pos - 1)
                                idx = -idx if reversed_idx else idx
                            exps.append(_BackReference(name, idx, frame_depth))
                case '(':  # Group syntax order is ([? [@ (subroutine)] [^ (frame)] [flags] [~ | >= | >! | <= | <! (behavior)] [<name>] (: | ; (capturing?))] (Expression))
                    name: Any = None
                    subroutine: bool = False
                    frame: bool = False
                    capturing: bool = flags.flagged("C")
                    behavior: Callable[[_Group], _Expression] | None = None
                    flg: _Flags = flags
                    group_start: int = context.pos - 1
                    if context.match("?"):
                        subroutine = context.match("@")
                        frame = context.match("^")
                        flg = flags.masked(context.read_while(_Flags.VALID_FLAGS))
                        if context.match_seq("~"): behavior = _AtomicGroup
                        elif context.match_seq(">="): behavior = _Lookahead
                        elif context.match_seq(">!"): behavior = _NegativeLookahead
                        elif context.match_seq("<="): behavior = _Lookbehind
                        elif context.match_seq("<!"): behavior = _NegativeLookbehind
                        name_start: int = context.pos
                        if context.match("<"):
                            name = context.read_while(VALID_NAME_CHARS)
                            context.assert_length(RecExUnclosedGroupNameException(context.expression, name_start, context.pos))
                            context.assert_char(">", RecExInvalidCharacterInGroupNameException(context.expression, name_start, context.pos))
                            if not name.strip(): raise RecExBlankGroupNameException(context.expression, name_start, context.pos)
                            if name in context.groups: raise RecExDuplicateGroupException(context.expression, context.groups[name], name_start, context.pos)
                            context.groups[name] = (name_start, context.pos)
                        context.assert_char(":;", RecExMissingGroupSettingTerminatorException(context.expression, group_start, context.pos))
                        capturing = context.last == ';'
                    if name is None and (subroutine or capturing):
                        name = context.counter
                        context.counter += 1
                        context.groups[name] = None
                    group: _Group = cls.compile(context, flg, False, capturing, frame, Frame(this_frame) if frame else this_frame, this_frame)
                    is_alt_static = is_alt_static and group.is_static
                    context.assert_char(")", RecExUnclosedGroupException(context.expression, group_start, context.pos))
                    wrapper: _Expression = group if behavior is None else behavior(group)
                    if subroutine:
                        context.subroutines[name] = wrapper
                        exps.append(_SubroutineDefinition())
                        if flg.flagged("R"):
                            exps.append(_SubroutineCall(name))
                            is_alt_static = False
                    else:
                        exps.append(wrapper)
                    if capturing: context.captures[name] = group
                case ')':
                    if is_root: raise RecExUnopenedGroupException(context.expression, context.pos - 1)
                    context.pos -= 1
                    break
                case '#' if flags.flagged("X"):
                    while True:
                        c = context.read()
                        if c == '\n' or c is None: break
                case ' ' | '\n' | '\t' | '\r' if flags.flagged("X"): pass
                case _: exps.append(_Literal(context.last))
        if alts:
            alts.append(_Group(exps, flags, False, False, False, is_alt_static, this_frame, this_caller))
            exps = [_Alteration(alts)]
        is_group_static = is_group_static and is_alt_static
        return _Group(exps, flags, is_capturing, is_frame, is_root, is_group_static, this_frame, this_caller)
    @staticmethod
    def _get_escape(c: str | None) -> _Expression | None:
        match c:
            case 'd': return _Digit(False)
            case 'D': return _Digit(True)
            case 'w': return _Word(False)
            case 'W': return _Word(True)
            case 's': return _Whitespace(False)
            case 'S': return _Whitespace(True)
            case 'v': return _VerticalWhitespace(False)
            case 'V': return _VerticalWhitespace(True)
            case 'h': return _HorizontalWhitespace(False)
            case 'H': return _HorizontalWhitespace(True)
            case 'b': return _WordBoundary(False)
            case 'B': return _WordBoundary(True)
            case 'a': return _AbsoluteStart(False)
            case 'A': return _AbsoluteStart(True)
            case 'z': return _AbsoluteEnd(False)
            case 'Z': return _AbsoluteEnd(True)
            case 'n': return _Literal('\n')
            case 'r': return _Literal('\r')
            case 't': return _Literal('\t')
            case 'f': return _Literal('\f')
            case '0': return _Literal('\0')
            case '\\' | '[' | ']' | '(' | ')' | '{' | '}' | '<' | '>' | '@' | '&' | '^' | '$' | '|' | '?' | '+' | '*' | '-' | '~' | '.' | ' ' | '#': return _Literal(c)
        return None
    @staticmethod
    def _assert_look_back(value: list[_Expression], error: BaseException) -> _Expression:
        if not value: raise error
        return value[-1]
    @staticmethod
    def _assert_escape(value: _Expression | None, error: BaseException) -> _Expression:
        if value is None: raise error
        return value
class _ReplacementCompiler:
    class _ReplacementCompileContext(_CompileContext):
        def __init__(self, expression: str) -> None:
            super().__init__(expression)
            self.captures_referenced: dict[Any, RecExUnknownCaptureGroupException] = {}
    @classmethod
    def compile(cls, context: _ReplacementCompileContext, root: bool) -> _ReplacementGroup:
        parts: list[_Part] = []
        while context.in_range():
            match context.read():
                case '&' | '?':
                    ref_type: str = context.last
                    reference_start: int = context.pos - 1
                    idx: int = -1
                    name: Any = None
                    if context.match("<", RecExIncompleteReferenceException(context.expression, reference_start, context.pos)):
                        name_start: int = context.pos - 1
                        name = context.read_while(VALID_NAME_CHARS)
                        context.assert_length(RecExUnclosedReferenceNameException(context.expression, name_start, context.pos))
                        context.assert_char(">", RecExInvalidCharacterInReferenceNameException(context.expression, name_start, context.pos))
                        if not name.strip(): raise RecExMissingReferenceNameException(context.expression, name_start, context.pos)
                    else:
                        name = context.read_while("0123456789")
                        context.assert_length(RecExMissingReferenceTerminatorException(context.expression, reference_start, context.pos))
                        context.assert_char(";", RecExInvalidReferenceNumberException(context.expression, reference_start, context.pos))
                        if not name: raise RecExMissingReferenceNumberException(context.expression, reference_start, context.pos)
                        name = int(name)
                        if name > 2_147_483_647: raise RecExReferenceNumberOverflowException(context.expression, reference_start + 1, context.pos - 1)
                    if context.match("["):
                        index_start: int = context.pos - 1
                        reversed_idx: bool = context.match("-")
                        index: str = context.read_while("0123456789")
                        context.assert_length(RecExUnclosedBackReferenceIndexException(context.expression, index_start, context.pos))
                        context.assert_char("]", RecExInvalidCharacterInBackReferenceIndexException(context.expression, index_start, context.pos))
                        if not index: raise RecExMissingBackReferenceIndexException(context.expression, index_start, context.pos - 1)
                        idx = int(index)
                        if idx > 2_147_483_647: raise RecExBackReferenceIndexOverflowException(context.expression, index_start + 1, context.pos - 1)
                        idx = -idx if reversed_idx else idx
                    if name not in context.captures_referenced: context.captures_referenced[name] = RecExUnknownCaptureGroupException(context.expression, reference_start, context.pos)
                    match ref_type:
                        case '&': parts.append(_Reference(name, idx))
                        case '?':
                            if not parts: raise RecExConditionalNoTargetException(context.expression, reference_start, context.pos)
                            elif isinstance(parts[-1], _PartGroup): parts.append(_IfElseBlock().push_group(parts.pop()).push_condition(_ReferenceCheck(name, idx)))
                            elif isinstance(parts[-1], _IfElseBlock):
                                last_block = parts[-1]
                                if last_block.condition_next(): last_block.push_condition(_ReferenceCheck(name, idx))
                                else: raise RecExDoubleConditionalException(context.expression, reference_start, context.pos)
                            else: raise RecExConditionalInvalidTargetException(context.expression, reference_start, context.pos)
                case '(':
                    group_start: int = context.pos - 1
                    behavior: Callable[[_ReplacementGroup], _PartGroup] | None = None
                    match context.read("+-*"):
                        case '+': behavior = _UpperCasingGroup
                        case '-': behavior = _LowerCasingGroup
                        case '*': behavior = _ReversingGroup
                    group: _ReplacementGroup = cls.compile(context, False)
                    context.assert_char(")", RecExUnclosedGroupException(context.expression, group_start, context.pos))
                    wrapper: _PartGroup = group if behavior is None else behavior(group)
                    if parts and isinstance(parts[-1], _IfElseBlock) and parts[-1].group_next(): parts[-1].push_group(wrapper)
                    else: parts.append(wrapper)
                case ')':
                    if root: raise RecExUnopenedGroupException(context.expression, context.pos - 1)
                    context.pos -= 1
                    break
                case '\\':
                    match context.read(error=RecExIncompleteEscapeSequenceException(context.expression, context.pos)):
                        case 'n': context.last = '\n'
                        case 'r': context.last = '\r'
                        case 't': context.last = '\t'
                        case 'f': context.last = '\f'
                        case '0': context.last = '\0'
                        case '\\' | '&' | '?' | '(' | ')': pass
                        case _: raise RecExInvalidEscapeSequenceException(context.expression, context.pos - 1)
                    if parts and isinstance(parts[-1], _Text): parts[-1].push(context.last)
                    else: parts.append(_Text(context.last))
                case _:
                    if parts and isinstance(parts[-1], _Text): parts[-1].push(context.last)
                    else: parts.append(_Text(context.last))
        return _ReplacementGroup(parts)
class _Flags:
    """Bitmask flag manager: uppercase characters set bits (ON), lowercase characters clear bits (OFF)."""
    FLAGS: dict[str, int] = {
        "I": 0b00000001,
        "M": 0b00000010,
        "S": 0b00000100,
        "U": 0b00001000,
        "X": 0b00010000,
        "C": 0b00100000,
        "L": 0b01000000,
        "R": 0b10000000,
    }
    VALID_FLAGS: str = "imsuxclrIMSUXCLR"
    def __init__(self, value: int) -> None:
        self._value: int = value
    def flagged(self, flags: str) -> bool:
        on, off = self._masks(flags)
        return (self._value & on) == on and (self._value & off) == 0
    def masked(self, flags: str) -> _Flags:
        on, off = self._masks(flags)
        return _Flags((self._value | on) & ~off)
    @classmethod
    def _masks(cls, flags: str) -> tuple[int, int]:
        on: int = 0b00000000
        off: int = 0b00000000
        for i, c in enumerate(flags):
            upper = c.upper()
            if upper not in cls.FLAGS:
                raise RecExInvalidFlagException(flags, i)
            if c.isupper():
                on |= cls.FLAGS[c]
            else:
                off |= cls.FLAGS[upper]
        return on, off
# endregion
# region Public Interface
class MatchContext:
    def __init__(self, subroutines: dict[Any, _Expression], captures: dict[Any, _Group | None], funcs: dict[Any, Callable[[MatchContext], str | None]]) -> None:
        self.subroutines: dict[Any, _Expression] = subroutines
        self.captures: dict[Any, _Group | None] = captures
        self.funcs: dict[Any, Callable[[MatchContext], str | None]] = funcs
        self.string: str = ""
        self.pos: int = 0
        self._max_steps: int = 1_000_000
        self._steps: int = 0
        self._timeout: int = 0
        self._deadline: int = 0
        self._max_depth: int = 1_000
        self._fn_read: bool = True
        self._fn_flags: _Flags | None = None
        self._fn_caller: Frame | None = None
        self._fn_depth: int = 0
    def _prepare_function(self, read: bool, flags: _Flags, caller: Frame | None, depth: int) -> None:
        self._fn_read = read
        self._fn_flags = flags
        self._fn_caller = caller
        self._fn_depth = depth
    def get_string(self) -> str:
        return self.string
    def get_pos(self) -> int:
        return self.pos
    def is_reading_forward(self) -> bool:
        return self._fn_read
    def is_flagged(self, flags: str) -> bool:
        return self._fn_flags is not None and self._fn_flags.flagged(flags)
    def caller(self) -> Frame | None:
        return self._fn_caller
    def group(self, name: Any) -> GroupResult:
        if name not in self.captures: raise RecExUnknownGroupException(name)
        grp: _Group | None = self.captures[name]
        return grp.groups() if grp is not None else GroupResult([])
    def depth(self) -> int:
        return self._fn_depth
    def _reset(self) -> None:
        self._steps = 0
        self._deadline = time.perf_counter_ns() + self._timeout if self._timeout > 0 else 0
        self._fn_flags = None
        self._fn_caller = None
    def _tick(self) -> None:
        if self._max_steps <= 0 and self._timeout <= 0:
            return
        self._steps += 1
        if self._max_steps > 0 and self._steps > self._max_steps: raise RecExStepLimitExceededException()
        if self._timeout > 0 and (self._steps & 1023) == 0 and time.perf_counter_ns() - self._deadline > 0: raise RecExTimeoutExceededException()
    def _depth_check(self, depth: int) -> None:
        if self._max_depth > 0 and depth > self._max_depth: raise RecExRecursionDepthExceededException()
class Pattern:
    """A compiled RecEx regular expression pattern.

    Supports advanced features including named and numbered capture groups,
    recursive subroutines, inline flag modifiers, custom user functions,
    execution limits (max steps, timeout, recursion depth), and bidirectional
    matching (forward and backward).

    Instances are created via :func:`compile` and are reusable across multiple
    match, search, split, tokenize, and replace operations.
    """
    # region Constructor
    def __init__(self, expression: str, flags: str = "") -> None:
        """Compiles a new RecEx pattern from an expression string and optional flags.

        Args:
            expression: The regular expression pattern string to compile.
            flags: Optional initial flag characters.
        """
        self._expression: str = expression
        self._compile_context: _PatternCompiler._PatternCompileContext = _PatternCompiler._PatternCompileContext(expression)
        self._flags: _Flags = _Flags(0b00101000).masked(flags)  # Flags C (Auto capturing) and U (Unicode mode) are on.
        self._compile_context.captures[0] = None
        self._root: _Group = _PatternCompiler.compile(self._compile_context, self._flags, True, True, True, Frame(None), None)
        self._compile_context.captures[0] = self._root
        self._compile_context.validate_subroutine_references()
        self._compile_context.validate_capture_references()
        self._context: MatchContext = self._compile_context.get_match_context_from()
        self._frozen: bool = False
        self._last: int = 0
    # endregion
    # region Private Implementation
    def _build_match_result(self) -> MatchResult:
        data: dict[Any, GroupResult] = {
            key: grp.groups()
            for key, grp in self._context.captures.items()
            if grp is not None
        }
        return MatchResult(data)
    # endregion
    # region Custom Function Configuration
    def put_func(self, name: str | int, function: Callable[[MatchContext], str | None]) -> None:
        """Registers a custom function under the specified name or numeric index.

        The function can be invoked from the expression using its name or index.
        The supplied function receives the current :class:`MatchContext` and
        returns a string (or None).

        Functions must be registered before the pattern's first match execution.
        Once execution begins, the pattern is frozen and no additional functions
        can be registered.

        Args:
            name: The name or numeric index used to reference the function in the expression.
            function: The function to register.

        Raises:
            RecExPatternFrozenException: If the pattern has already been frozen.
        """
        if self._frozen:
            raise RecExPatternFrozenException()
        self._compile_context.put_func(name, function)
    # endregion
    # region Execution Limits
    def set_max_steps(self, max_steps: int) -> None:
        """Sets the maximum number of execution steps allowed during a match attempt.

        A non-positive value disables the step limit.

        Args:
            max_steps: The maximum number of execution steps, or a non-positive
                value to disable the limit.
        """
        self._context._max_steps = max_steps
    def set_timeout(self, timeout: int) -> None:
        """Sets the maximum execution time allowed for a match attempt.

        The timeout is specified in nanoseconds. A non-positive value disables
        the timeout limit.

        Args:
            timeout: The maximum execution time in nanoseconds, or a non-positive
                value to disable the limit.
        """
        self._context._timeout = timeout
    def set_max_depth(self, max_depth: int) -> None:
        """Sets the maximum recursion depth allowed during a match attempt.

        A non-positive value disables the recursion depth limit.

        Args:
            max_depth: The maximum recursion depth, or a non-positive value
                to disable the limit.
        """
        self._context._max_depth = max_depth
    # endregion
    # region Pattern Initialization
    def validate_functions_and_freeze(self) -> None:
        """Validates all registered function references and freezes the pattern's function configuration.

        After this method completes, no additional custom functions can be
        registered. Subsequent calls have no effect.

        Raises:
            RecExUnknownFunctionException: If the expression references a
                function that has not been registered.
        """
        if self._frozen: return
        self._compile_context.validate_function_references()
        self._compile_context = None  # type: ignore[assignment]
        self._frozen = True
    # endregion
    # region Internal Types
    class FindIterator(Iterator["MatchResult"], Iterable["MatchResult"]):
        """Iterates over successive non-overlapping matches of a pattern within
        an input string.

        The iterator searches in the configured read direction and produces
        each match as a :class:`MatchResult`. An optional match limit can restrict
        the number of results produced.

        This class implements both :class:`~collections.abc.Iterator` and
        :class:`~collections.abc.Iterable`, allowing it to be used directly
        in ``for`` loops.

        Instances are obtained through the pattern's search methods; the
        constructor is not intended to be called directly.

        This is a single-pass iterator.
        """
        def __init__(self, pat: Pattern, string: str, start: int, limit: int, read: bool) -> None:
            self._pat: Pattern = pat
            self._string: str = string
            self._limit: int = limit
            self._read: bool = read
            self._count: int = 0
            self._start: int = start
            self._buffer: MatchResult | None = None
            self._consumed: bool = True
            self._finished: bool = False
        def __iter__(self) -> Iterator[MatchResult]:
            """Returns this iterator.

            Returns:
                This iterator.
            """
            return self
        def has_next(self) -> bool:
            if not self._consumed: return True
            if self._finished: return False
            if self._count >= self._limit and self._limit > 0: return False
            self._buffer = self._pat.find(self._string, self._start, self._read)
            if self._buffer is None:
                self._finished = True
                return False
            if self._pat._context.pos != self._pat._last: self._start = self._pat._context.pos
            elif (self._pat._last == len(self._string)) if self._read else (self._pat._last == 0): self._finished = True
            else: self._start = self._pat._last + (1 if self._read else -1)
            self._count += 1
            self._consumed = False
            return True
        def __next__(self) -> MatchResult:
            if self.has_next():
                self._consumed = True
                assert self._buffer is not None
                return self._buffer
            raise StopIteration
    class OverlappingFindIterator(Iterator["MatchResult"], Iterable["MatchResult"]):
        """Iterates over successive, potentially overlapping matches of a pattern
        within an input string.

        The iterator searches in the configured read direction and produces
        each match as a :class:`MatchResult`. An optional match limit can restrict
        the number of results produced.

        This class implements both :class:`~collections.abc.Iterator` and
        :class:`~collections.abc.Iterable`, allowing it to be used directly
        in ``for`` loops.

        Instances are obtained through the pattern's overlapping search methods;
        the constructor is not intended to be called directly.

        This is a single-pass iterator.
        """
        def __init__(self, pat: Pattern, string: str, start: int, limit: int, read: bool) -> None:
            self._pat: Pattern = pat
            self._string: str = string
            self._limit: int = limit
            self._read: bool = read
            self._count: int = 0
            self._start: int = start
            self._buffer: MatchResult | None = None
            self._consumed: bool = True
            self._finished: bool = False
        def __iter__(self) -> Iterator[MatchResult]:
            """Returns this iterator.

            Returns:
                This iterator.
            """
            return self
        def has_next(self) -> bool:
            """Returns whether another match is available.

            Returns:
                True if another match is available; False otherwise.
            """
            if not self._consumed: return True
            if self._finished: return False
            if self._count >= self._limit and self._limit > 0: return False
            self._buffer = self._pat.find(self._string, self._start, self._read)
            if self._buffer is None:
                self._finished = True
                return False
            if (self._pat._last == len(self._string)) if self._read else (self._pat._last == 0): self._finished = True
            else: self._start = self._pat._last + (1 if self._read else -1)
            self._count += 1
            self._consumed = False
            return True
        def __next__(self) -> MatchResult:
            """Returns the next element.

            Returns:
                The next element.

            Raises:
                StopIteration: If no more elements are available.
            """
            if self.has_next():
                self._consumed = True
                assert self._buffer is not None
                return self._buffer
            raise StopIteration
    class SplitIterator(Iterator[str], Iterable[str]):
        """Iterates over the substrings produced by splitting an input string
        at successive matches of a pattern.

        The iterator searches in the configured read direction and produces
        each resulting substring as a :class:`str`. An optional limit restricts
        the number of splits performed, allowing up to one more substring than
        the specified limit to be produced.

        Instances are obtained through the pattern's splitting methods;
        the constructor is not intended to be called directly.

        This is a single-pass iterator.
        """
        def __init__(self, pat: Pattern, string: str, start: int, limit: int, read: bool) -> None:
            self._pat: Pattern = pat
            self._string: str = string
            self._limit: int = limit
            self._read: bool = read
            self._count: int = 0
            self._start: int = start
            self._anchor: int = 0 if read else len(string)
            self._buffer: str | None = None
            self._consumed: bool = True
            self._finished: bool = False
            self._exhausted: bool = False
        def __iter__(self) -> Iterator[str]:
            """Returns this iterator.

            Returns:
                This iterator.
            """
            return self
        def has_next(self) -> bool:
            """Returns whether another match is available.

            Returns:
                True if another match is available; False otherwise.
            """
            if not self._consumed: return True
            if self._finished: return False
            if not self._exhausted and not (self._count >= self._limit and self._limit > 0) and self._pat.search(self._string, self._start, self._read):
                if self._read: self._buffer = self._string[self._anchor : self._pat._last]
                else: self._buffer = self._string[self._pat._last : self._anchor]
                if self._pat._context.pos != self._pat._last: self._start = self._pat._context.pos
                elif (self._pat._last == len(self._string)) if self._read else (self._pat._last == 0): self._exhausted = True
                else: self._start = self._pat._last + (1 if self._read else -1)
                self._anchor = self._pat._context.pos
                self._consumed = False
                self._count += 1
                return True
            else:
                if self._read: self._buffer = self._string[self._anchor : len(self._string)]
                else: self._buffer = self._string[0 : self._anchor]
                self._finished = True
                self._consumed = False
                return True
        def __next__(self) -> str:
            """Returns the next element.

            Returns:
                The next element.

            Raises:
                StopIteration: If no more elements are available.
            """
            if self.has_next():
                self._consumed = True
                assert self._buffer is not None
                return self._buffer
            raise StopIteration
    class TokenIterator(Iterator["Pattern.Token"], Iterable["Pattern.Token"]):
        """Iterates over the tokens produced by dividing an input string around
        successive matches of a pattern.

        The iterator searches in the configured read direction and produces
        each token as a :class:`Token`. Tokens represent either a substring between
        matches or a match itself. An optional match limit can restrict the number
        of matches processed.

        Instances are obtained through the pattern's tokenizing methods;
        the constructor is not intended to be called directly.

        This is a single-pass iterator.
        """
        def __init__(self, pat: Pattern, string: str, start: int, limit: int, read: bool) -> None:
            self._it: Pattern.FindIterator = Pattern.FindIterator(pat, string, start, limit, read)
            self._string: str = string
            self._read: bool = read
            self._anchor: int = 0 if read else len(string)
            self._buffer: Pattern.Token | None = None
            self._find: MatchResult | None = None
            self._consumed: bool = True
            self._finished: bool = False
        def __iter__(self) -> Iterator[Pattern.Token]:
            """Returns this iterator.

            Returns:
                This iterator.
            """
            return self
        def has_next(self) -> bool:
            """Returns whether another match is available.

            Returns:
                True if another match is available; False otherwise.
            """
            if not self._consumed: return True
            if self._finished: return False
            if self._find is None:
                if self._it.has_next():
                    self._find = next(self._it)
                    # When read = False, find.start() > find.end(), so string[find.start():anchor] slices in ascending order and find.end() is the next boundary.
                    if self._read: self._buffer = Pattern.Token(self._string[self._anchor : self._find.start()])
                    else: self._buffer = Pattern.Token(self._string[self._find.start() : self._anchor])
                    self._anchor = self._find.end()
                    self._consumed = False
                    return True
                else:
                    if self._read: self._buffer = Pattern.Token(self._string[self._anchor : len(self._string)])
                    else: self._buffer = Pattern.Token(self._string[0 : self._anchor])
                    self._finished = True
                    self._consumed = False
                    return True
            else:
                self._buffer = Pattern.Token(self._find)
                self._consumed = False
                self._find = None
                return True
        def __next__(self) -> Pattern.Token:
            """Returns the next element.

            Returns:
                The next element.

            Raises:
                StopIteration: If no more elements are available.
            """
            if self.has_next():
                self._consumed = True
                assert self._buffer is not None
                return self._buffer
            raise StopIteration
    class Token:
        """Represents a segment produced during tokenization, either unmatched text
        between pattern matches or a matched portion of the input.

        A token provides access to its text value and, when it represents
        a match, the corresponding :class:`MatchResult`.

        Instances are produced by the pattern's tokenizing methods; the
        constructor is not intended to be called directly.
        """
        def __init__(self, value_or_find: str | MatchResult) -> None:
            if isinstance(value_or_find, MatchResult):
                self._string: str = value_or_find.value()
                self._match: MatchResult | None = value_or_find
            else:
                self._string = value_or_find
                self._match = None
        def value(self) -> str:
            """Returns the text represented by this token.

            Returns:
                The token's text.
            """
            return self._string
        def is_match(self) -> bool:
            """Returns whether this token represents a match.

            Returns:
                True if this token represents a match; False otherwise.
            """
            return self._match is not None
        def match(self) -> MatchResult | None:
            """Returns the match associated with this token.

            Returns:
                The associated match, or None if this token represents unmatched text.
            """
            return self._match
    # endregion
    # region Pattern Matching & Searching
    # region looking_at()
    def looking_at(self, string: str, start: int = 0, read: bool = True) -> bool:
        """Attempts to match the pattern at the specified position.

        Args:
            string: The input string to match against.
            start: The position at which matching begins.
            read: True to read forward; False to read backward.

        Returns:
            True if the pattern matches at the specified position; False otherwise.
        """
        self.validate_functions_and_freeze()
        self._last = start
        self._context.pos = start
        self._context.string = string
        self._root.reset()
        for sub in self._context.subroutines.values():
            sub.reset()
        self._context._reset()
        return self._root.process(self._context, True, read, None, None, 0)
    # endregion
    # region matches()
    def matches(self, string: str, read: bool = True) -> bool:
        """Attempts to match the entire input string.

        Args:
            string: The input string to match against.
            read: True to read forward; False to read backward.

        Returns:
            True if the entire input string is matched; False otherwise.
        """
        target: int = len(string) if read else 0
        if not self.looking_at(string, 0 if read else len(string), read): return False
        while self._context.pos != target:
            if not self._root.process(self._context, False, read, None, None, 0): return False
        return True
    # endregion
    # region search()
    def search(self, string: str, start: int = 0, read: bool = True) -> bool:
        """Searches the input string for a match, beginning at the specified position.

        Args:
            string: The input string to search.
            start: The position at which searching begins.
            read: True to search forward; False to search backward.

        Returns:
            True if a match is found; False otherwise.
        """
        while 0 <= start <= len(string):
            if self.looking_at(string, start, read): return True
            start += 1 if read else -1
        return False
    # endregion
    # region match()
    def match(self, string: str, start: int = 0, read: bool = True) -> MatchResult | None:
        """Attempts to match the pattern at the specified position.

        Args:
            string: The input string to match against.
            start: The position at which matching begins.
            read: True to read forward; False to read backward.

        Returns:
            The match result, or None if no match is found.
        """
        return self._build_match_result() if self.looking_at(string, start, read) else None
    # endregion
    # region full_match()
    def full_match(self, string: str, read: bool = True) -> MatchResult | None:
        """Attempts to match the entire input string.

        Args:
            string: The input string to match against.
            read: True to read forward; False to read backward.

        Returns:
            The match result, or None if no match is found.
        """
        return self._build_match_result() if self.matches(string, read) else None
    # endregion
    # region find()
    def find(self, string: str, start: int = 0, read: bool = True) -> MatchResult | None:
        """Searches the input string for a match, beginning at the specified position.

        Args:
            string: The input string to search.
            start: The position at which searching begins.
            read: True to search forward; False to search backward.

        Returns:
            The first match result, or None if no match is found.
        """
        return self._build_match_result() if self.search(string, start, read) else None
    # endregion
    # region count()
    def count(self, string: str, start: int = 0, read: bool = True) -> int:
        """Counts the non-overlapping matches in the input string, beginning at the
        specified position.

        Args:
            string: The input string to search.
            start: The position at which searching begins.
            read: True to search forward; False to search backward.

        Returns:
            The number of matches found.
        """
        total: int = 0
        while True:
            if not self.search(string, start, read): return total
            total += 1
            if self._context.pos != self._last: start = self._context.pos
            elif (self._last == len(string)) if read else (self._last == 0): return total
            else: start = self._last + (1 if read else -1)
    # endregion
    # region count_overlapping()
    def count_overlapping(self, string: str, start: int = 0, read: bool = True) -> int:
        """Counts the overlapping matches in the input string, beginning at the
        specified position.

        Args:
            string: The input string to search.
            start: The position at which searching begins.
            read: True to search forward; False to search backward.

        Returns:
            The number of matches found.
        """
        total: int = 0
        while True:
            if not self.search(string, start, read): return total
            total += 1
            if (self._last == len(string)) if read else (self._last == 0): return total
            else: start = self._last + (1 if read else -1)
    # endregion
    # region before()
    def before(self, string: str, start: int = 0, read: bool = True) -> str | None:
        """Searches the input string for a match, beginning at the specified position,
        and returns the portion of the string preceding the match.

        Args:
            string: The input string to search.
            start: The position at which searching begins.
            read: True to search forward; False to search backward.

        Returns:
            The portion of the string before the match, or None if no match is found.
        """
        return string[0 : self._last if read else self._context.pos] if self.search(string, start, read) else None
    # endregion
    # region after()
    def after(self, string: str, start: int = 0, read: bool = True) -> str | None:
        """Searches the input string for a match, beginning at the specified position,
        and returns the portion of the string following the match.

        Args:
            string: The input string to search.
            start: The position at which searching begins.
            read: True to search forward; False to search backward.

        Returns:
            The portion of the string after the match, or None if no match is found.
        """
        return string[self._context.pos if read else self._last : len(string)] if self.search(string, start, read) else None
    # endregion
    # region find_iterator()
    def find_iterator(self, string: str, start: int = 0, limit: int = 0, read: bool = True) -> FindIterator:
        """Creates an iterator over matches in the input string, beginning at the
        specified position and reading in the specified direction.

        Args:
            string: The input string to search.
            start: The position at which searching begins.
            limit: The maximum number of matches to return, or a non-positive value for no limit.
            read: True to search forward; False to search backward.

        Returns:
            An iterator over the matches found.
        """
        return Pattern.FindIterator(self, string, start, limit, read)
    # endregion
    # region find_all()
    def find_all(self, string: str, start: int = 0, limit: int = 0, read: bool = True) -> list[MatchResult]:
        """Finds all non-overlapping matches in the input string, beginning at the
        specified position and reading in the specified direction.

        Args:
            string: The input string to search.
            start: The position at which searching begins.
            limit: The maximum number of matches to return, or a non-positive value for no limit.
            read: True to search forward; False to search backward.

        Returns:
            A list containing the matches found, or an empty list if no matches are found.
        """
        results: list[MatchResult] = []
        for match_res in self.find_iterator(string, start, limit, read):
            results.append(match_res)
        return results
    # endregion
    # region overlapping_find_iterator()
    def overlapping_find_iterator(self, string: str, start: int = 0, limit: int = 0, read: bool = True) -> OverlappingFindIterator:
        """Creates an iterator over overlapping matches in the input string, beginning
        at the specified position and reading in the specified direction.

        Args:
            string: The input string to search.
            start: The position at which searching begins.
            limit: The maximum number of matches to return, or a non-positive value for no limit.
            read: True to search forward; False to search backward.

        Returns:
            An iterator over the matches found.
        """
        return Pattern.OverlappingFindIterator(self, string, start, limit, read)
    # endregion
    # region find_all_overlapping()
    def find_all_overlapping(self, string: str, start: int = 0, limit: int = 0, read: bool = True) -> list[MatchResult]:
        """Finds all overlapping matches in the input string, beginning at the
        specified position and reading in the specified direction.

        Args:
            string: The input string to search.
            start: The position at which searching begins.
            limit: The maximum number of matches to return, or a non-positive value for no limit.
            read: True to search forward; False to search backward.

        Returns:
            A list containing the matches found, or an empty list if no matches are found.
        """
        results: list[MatchResult] = []
        for match_res in self.overlapping_find_iterator(string, start, limit, read):
            results.append(match_res)
        return results
    # endregion
    # region split_iterator()
    def split_iterator(self, string: str, start: int = 0, limit: int = 0, read: bool = True) -> SplitIterator:
        """Creates an iterator over the substrings produced by splitting the input
        string around matches, beginning at the specified position and reading
        in the specified direction.

        Args:
            string: The input string to split.
            start: The position at which searching begins.
            limit: The maximum number of matches to split on, or a non-positive value for no limit.
            read: True to search forward; False to search backward.

        Returns:
            An iterator over the resulting substrings.
        """
        return Pattern.SplitIterator(self, string, start, limit, read)
    # endregion
    # region split()
    def split(self, string: str, start: int = 0, limit: int = 0, read: bool = True) -> list[str]:
        """Splits the input string around matches, beginning at the specified position
        and reading in the specified direction.

        Args:
            string: The input string to split.
            start: The position at which searching begins.
            limit: The maximum number of matches to split on, or a non-positive value for no limit.
            read: True to search forward; False to search backward.

        Returns:
            A list containing the resulting substrings.
        """
        results: list[str] = []
        for part in self.split_iterator(string, start, limit, read):
            results.append(part)
        return results
    # endregion
    # region token_iterator()
    def token_iterator(self, string: str, start: int = 0, limit: int = 0, read: bool = True) -> TokenIterator:
        """Creates an iterator over the tokens produced by matching against the input
        string, beginning at the specified position and reading in the specified
        direction.

        Args:
            string: The input string to tokenize.
            start: The position at which searching begins.
            limit: The maximum number of matches to include, or a non-positive value for no limit.
            read: True to search forward; False to search backward.

        Returns:
            An iterator over the resulting tokens.
        """
        return Pattern.TokenIterator(self, string, start, limit, read)
    # endregion
    # region tokenize()
    def tokenize(self, string: str, start: int = 0, limit: int = 0, read: bool = True) -> list[Token]:
        """Tokenizes the input string by matching against it, beginning at the
        specified position and reading in the specified direction.

        Args:
            string: The input string to tokenize.
            start: The position at which searching begins.
            limit: The maximum number of matches to include, or a non-positive value for no limit.
            read: True to search forward; False to search backward.

        Returns:
            A list containing the resulting tokens.
        """
        results: list[Pattern.Token] = []
        for token in self.token_iterator(string, start, limit, read):
            results.append(token)
        return results
    # endregion
    # region replace()
    def replace(
        self,
        string: str,
        replacement: Callable[[MatchResult], str] | Replacement | str,
        start: int = 0,
        limit: int = 0,
        read: bool = True,
    ) -> str:
        """Replaces matches in the input string using a function, compiled Replacement,
        or replacement expression string, beginning at the specified position and
        reading in the specified direction.

        Portions of the input string that do not match are preserved.

        Args:
            string: The input string to process.
            replacement: A callable receiving each MatchResult, a compiled Replacement,
                or a replacement expression string.
            start: The position at which searching begins.
            limit: The maximum number of matches to replace, or a non-positive value for no limit.
            read: True to search forward; False to search backward.

        Returns:
            The resulting string with the matches replaced.

        Raises:
            RecExReplacementCompilerException: If the replacement expression contains invalid syntax.
            RecExUnknownCaptureGroupException: If the replacement references a capture group that
                does not exist in this pattern.
        """
        if isinstance(replacement, str):
            replacement = Replacement(replacement)
        if isinstance(replacement, Replacement):
            func: Callable[[MatchResult], str] = replacement._validate_capture_references(self).format
        else:
            func = replacement

        result: list[str] = []
        for token in self.token_iterator(string, start, limit, read):
            if token.is_match():
                match_res = token.match()
                assert match_res is not None
                result.append(func(match_res))
            else:
                result.append(token.value())
        return "".join(result)
    # endregion
    # endregion
class Replacement:
    """Represents a compiled replacement expression that can be used to generate
    replacement text from match results.

    A replacement expression is compiled when a ``Replacement`` object
    is constructed. The resulting object can then be reused to format multiple
    match results without recompiling the expression.

    Capture group references are validated against the pattern when the
    replacement is used. A replacement can therefore be compiled independently
    of the pattern it will eventually be used with.
    """
    # region Replacement Construction
    def __init__(self, expression: str) -> None:
        """Compiles a replacement expression into a reusable ``Replacement``.

        Capture group references are recorded during compilation and validated
        against a pattern when the replacement is applied.

        Args:
            expression: The replacement expression to compile.

        Raises:
            RecExReplacementCompilerException: If the expression contains invalid syntax.
        """
        context: _ReplacementCompiler._ReplacementCompileContext = (
            _ReplacementCompiler._ReplacementCompileContext(expression)
        )
        self._root: _ReplacementGroup = _ReplacementCompiler.compile(context, True)
        self._captures_referenced: dict[Any, RecExUnknownCaptureGroupException] = context.captures_referenced
        self._last_validated: Pattern | None = None
    # endregion
    # region Capture Reference Validation
    def _validate_capture_references(self, pattern: Pattern) -> Replacement:
        if pattern is self._last_validated or not self._captures_referenced: return self
        for key, error in self._captures_referenced.items():
            if key not in pattern._context.captures: raise error
        self._last_validated = pattern
        return self
    # endregion
    # region Replacement Formatting
    def format(self, result: MatchResult) -> str:
        """Formats the specified match result using this replacement expression.

        The match result is used to resolve capture group references and
        generate the resulting replacement string. This method can be used
        independently of pattern matching, provided a suitable :class:`MatchResult`
        is available.

        Args:
            result: The match result to format.

        Returns:
            The formatted replacement string.
        """
        return self._root.process(result)
    # endregion
class MatchResult:
    """Represents the result of a pattern match, providing access to the
    capture groups and their captured values.

    A ``MatchResult`` contains the capture data produced by a match
    and can be used independently of the pattern that produced it.
    """
    def __init__(self, results: dict[Any, GroupResult]) -> None:
        self._results: dict[Any, GroupResult] = results
    def group(self, name: str | int) -> GroupResult:
        """Retrieves the capture group with the specified name or index.

        Args:
            name: The name of the capture group, or its index where ``0`` represents
                the entire match.

        Returns:
            The :class:`GroupResult` associated with the specified group.

        Raises:
            RecExUnknownGroupException: If no capture group with the specified name or index exists.
        """
        result: GroupResult | None = self._results.get(name)
        if result is None: raise RecExUnknownGroupException(name)
        return result
    def value(self) -> str:
        """Returns the full matched substring.

        Returns:
            The text matched by the pattern.
        """
        return self._results[0].capture(0).value()  # type: ignore[return-value]
    def start(self) -> int:
        """Returns the index at which the match began.

        Returns:
            The starting index of the match.
        """
        return self._results[0].capture(0).start()  # type: ignore[return-value]
    def end(self) -> int:
        """Returns the index at which the match ended.

        Returns:
            The ending index of the match.
        """
        return self._results[0].capture(0).end()  # type: ignore[return-value]
    def left(self) -> int:
        """Returns the leftmost index of the match.

        Returns:
            The leftmost index of the match.
        """
        return self._results[0].capture(0).left()  # type: ignore[return-value]
    def right(self) -> int:
        """Returns the rightmost index of the match.

        Returns:
            The rightmost index of the match.
        """
        return self._results[0].capture(0).right()  # type: ignore[return-value]
    def span(self) -> Span:
        """Returns the span occupied by the match.

        Returns:
            The :class:`Span` of the match.
        """
        return self._results[0].capture(0).span()  # type: ignore[return-value]
    def root_frame(self) -> Frame:
        """Returns the root frame associated with the match.

        Returns:
            The :class:`Frame` in which the match originated.
        """
        return self._results[0].capture(0).frame()
class GroupResult:
    """Represents the collection of captures produced by a capture group
    during a pattern match.

    A ``GroupResult`` provides access to individual captures and
    supports filtering them by their calling frame or captured span.
    """
    def __init__(self, captures: list[Capture]) -> None:
        self._captures: list[Capture] = captures
    def in_frame(self, frame: Frame) -> GroupResult:
        """Returns a group result containing only captures associated with the
        specified frame.

        Args:
            frame: The frame used to filter the captures.

        Returns:
            A :class:`GroupResult` containing captures associated with the specified frame.
        """
        return GroupResult([capture for capture in self._captures if capture.was_called_by(frame)])
    def in_span(self, span: Span) -> CapturedGroupResult:
        """Returns a group result containing only captured captures whose spans
        are fully contained within the specified span.

        Captures that were not captured are excluded from the result.

        Args:
            span: The span used to filter the captures.

        Returns:
            A :class:`CapturedGroupResult` containing the matching captures.
        """
        return CapturedGroupResult([capture for capture in self._captures if capture.is_captured() and span.contains(capture.span())])  # type: ignore[arg-type, misc]
    def captured(self) -> CapturedGroupResult:
        """Returns a group result containing only captures that were successfully
        captured.

        Captures that were not captured are excluded from the result.

        Returns:
            A :class:`CapturedGroupResult` containing only captured entries.
        """
        return CapturedGroupResult([capture for capture in self._captures if capture.is_captured()])  # type: ignore[misc]
    def captures(self) -> list[Capture]:
        """Returns a list containing all captures in this group result.

        The returned list is a copy; modifying it does not affect this
        group result.

        Returns:
            A list containing all captures.
        """
        return self._captures.copy()
    def values(self) -> list[str | None]:
        """Returns a list containing the values of all captures in this group result.

        Entries may be ``None`` when the corresponding capture has no
        captured value.

        Returns:
            A list containing the capture values.
        """
        return [capture.value() for capture in self._captures]
    def value(self, index: int = -1) -> str | None:
        """Returns the value of the capture at the specified index.

        Negative indices count backward from the end of the capture list,
        with ``-1`` referring to the last capture.

        Args:
            index: The index of the capture (defaults to ``-1``).

        Returns:
            The capture value, or ``None`` if the capture has no captured value.
        """
        return self.capture(index).value()
    def span(self, index: int = -1) -> Span | None:
        """Returns the span of the capture at the specified index.

        Negative indices count backward from the end of the capture list,
        with ``-1`` referring to the last capture.

        Args:
            index: The index of the capture (defaults to ``-1``).

        Returns:
            The capture span, or ``None`` if the capture has no captured span.
        """
        return self.capture(index).span()
    def capture(self, index: int = -1) -> Capture:
        """Returns the capture at the specified index.

        Negative indices count backward from the end of the capture list,
        with ``-1`` referring to the last capture.

        Args:
            index: The index of the capture (defaults to ``-1``).

        Returns:
            The capture at the specified index, or a :class:`MissingCapture` if out of bounds.
        """
        if index < 0: index += len(self._captures)
        if index < 0 or index >= len(self._captures): return MissingCapture(None, None)
        return self._captures[index]
    def _in_bounds(self, index: int) -> bool:
        if index < 0: index += len(self._captures)
        return 0 <= index < len(self._captures)
class CapturedGroupResult(GroupResult):
    """Represents a group result containing only successfully captured results.

    A ``CapturedGroupResult`` extends :class:`GroupResult` while
    providing access to captures as :class:`CaptureResult` instances.
    """
    def __init__(self, captures: list[CaptureResult]) -> None:
        super().__init__(captures)  # type: ignore[arg-type]
    def in_frame(self, frame: Frame) -> CapturedGroupResult:
        """Returns a captured group result containing only captures associated
        with the specified frame.

        Args:
            frame: The frame used to filter the captures.

        Returns:
            A :class:`CapturedGroupResult` containing captures associated with the specified frame.
        """
        return CapturedGroupResult([capture for capture in self.captures() if capture.was_called_by(frame)])
    def in_span(self, span: Span) -> CapturedGroupResult:
        """Returns a captured group result containing only captures whose spans
        are fully contained within the specified span.

        Args:
            span: The span used to filter the captures.

        Returns:
            A :class:`CapturedGroupResult` containing the matching captures.
        """
        return CapturedGroupResult([capture for capture in self.captures() if span.contains(capture.span())])
    def captures(self) -> list[CaptureResult]:
        """Returns a list containing all captures in this group result.

        The returned list is a copy; modifying it does not affect this
        group result.

        Returns:
            A list containing all captured results.
        """
        return super().captures()  # type: ignore[return-value]
    def values(self) -> list[str]:
        """Returns a list containing the values of all captures in this group result.

        Unlike :meth:`GroupResult.values`, no entries in the returned
        list are ``None``.

        Returns:
            A list containing all captured values.
        """
        return super().values()  # type: ignore[return-value]
    def value(self, index: int = -1) -> str:
        """Returns the value of the capture at the specified index.

        Negative indices count backward from the end of the capture list,
        with ``-1`` referring to the last capture.

        Args:
            index: The index of the capture (defaults to ``-1``).

        Returns:
            The value of the specified captured result.
        """
        return super().value(index)  # type: ignore[return-value]
    def span(self, index: int = -1) -> Span:
        """Returns the span of the capture at the specified index.

        Negative indices count backward from the end of the capture list,
        with ``-1`` referring to the last capture.

        Args:
            index: The index of the capture (defaults to ``-1``).

        Returns:
            The span of the specified captured result.
        """
        return super().span(index)  # type: ignore[return-value]
    def capture(self, index: int = -1) -> CaptureResult:
        """Returns the capture at the specified index.

        Negative indices count backward from the end of the capture list,
        with ``-1`` referring to the last capture.

        Args:
            index: The index of the capture (defaults to ``-1``).

        Returns:
            The captured result at the specified index.
        """
        return super().capture(index)  # type: ignore[return-value]
class Capture(ABC):
    """Represents a capture group result within a pattern match.

    A capture records its associated frame and caller, along with
    information describing whether the capture was successfully completed.

    Concrete capture types represent the different states a capture
    can be in, such as a successfully captured result, an open capture,
    or a capture that was never encountered.
    """
    def __init__(self, this_frame: Frame | None, this_caller: Frame | None) -> None:
        # `this_frame` is the lexical/recursive frame owned by this group (if `^` was set);
        # `this_caller` is the frame active when the group was entered (used by in_frame() and &^ backreferences).
        self._this_frame: Frame | None = this_frame
        self._this_caller: Frame | None = this_caller
    # `start` and `end` reflect match direction (start > end when read = False);
    # `left()` and `right()` normalize them to ascending string indices for Span/substring slicing.
    def was_called_by(self, frame: Frame) -> bool:
        """Returns whether this capture was called by the specified frame.

        Args:
            frame: The frame to check against.

        Returns:
            True if this capture was called by the specified frame.
        """
        return self._this_caller == frame
    def frame(self) -> Frame | None:
        """Returns the frame associated with this capture.

        Returns:
            The :class:`Frame` owned by the capture group.
        """
        return self._this_frame
    def caller(self) -> Frame | None:
        """Returns the frame that called the capture group.

        Returns:
            The calling :class:`Frame`.
        """
        return self._this_caller
    def is_captured(self) -> bool:
        """Returns whether this capture was successfully completed.

        Returns:
            True if this capture represents a successfully completed capture.
        """
        return False
    def is_open(self) -> bool:
        """Returns whether this capture is still open.

        Returns:
            True if this capture has been opened but not yet completed.
        """
        return False
    def is_missing(self) -> bool:
        """Returns whether this capture was never encountered.

        Returns:
            True if this capture was never encountered during matching.
        """
        return False
    def value(self) -> str | None:
        """Returns the substring captured by this capture.

        Returns:
            The captured substring, or None if no value was captured.
        """
        return None
    def span(self) -> Span | None:
        """Returns the span occupied by this capture.

        Returns:
            The :class:`Span` occupied by this capture, or None if the capture was not completed.
        """
        return None
    def start(self) -> int | None:
        """Returns the starting index of this capture, relative to the direction of matching.

        Returns:
            The starting index, or None if the capture was never encountered.
        """
        return None
    def end(self) -> int | None:
        """Returns the ending index of this capture, relative to the direction of matching.

        Returns:
            The ending index, or None if the capture was not completed.
        """
        return None
    def left(self) -> int | None:
        """Returns the leftmost index occupied by this capture.

        Returns:
            The leftmost index, or None if the capture was not completed.
        """
        return None
    def right(self) -> int | None:
        """Returns the rightmost index occupied by this capture.

        Returns:
            The rightmost index, or None if the capture was not completed.
        """
        return None
class CaptureResult(Capture):
    """Represents a successfully completed capture within a pattern match.

    A ``CaptureResult`` contains the substring captured by a group,
    together with the starting and ending indices of that capture.

    Unlike other :class:`Capture` types, a ``CaptureResult`` is always
    successfully completed and provides access to its captured value and
    positional information.

    The starting and ending indices reflect the direction of matching,
    while the leftmost and rightmost indices are normalized to ascending
    string positions and are used to define the capture's :class:`Span`.
    """
    def __init__(self, match: str, start: int, end: int, this_frame: Frame | None, this_caller: Frame | None) -> None:
        super().__init__(this_frame, this_caller)
        self._match: str = match
        self._start: int = start
        self._end: int = end
    def is_captured(self) -> bool:
        """Returns True, as this capture was successfully completed.

        Returns:
            True.
        """
        return True
    def value(self) -> str:
        """Returns the substring captured by this capture.

        Returns:
            The captured substring.
        """
        return self._match
    def span(self) -> Span:
        """Returns the span occupied by this capture.

        Returns:
            The :class:`Span` occupied by this capture.
        """
        return Span(self.left(), self.right())
    def start(self) -> int:
        """Returns the starting index of this capture, relative to the direction of matching.

        Returns:
            The starting index.
        """
        return self._start
    def end(self) -> int:
        """Returns the ending index of this capture, relative to the direction of matching.

        Returns:
            The ending index.
        """
        return self._end
    def left(self) -> int:
        """Returns the leftmost index occupied by this capture.

        Returns:
            The leftmost index.
        """
        return min(self._start, self._end)
    def right(self) -> int:
        """Returns the rightmost index occupied by this capture.

        Returns:
            The rightmost index.
        """
        return max(self._start, self._end)
class OpenCapture(Capture):
    """Represents a capture that has been opened but not yet completed.

    An ``OpenCapture`` records the starting index of a capture
    whose matching expression has begun but has not yet finished.

    Unlike a completed :class:`CaptureResult`, an ``OpenCapture``
    does not yet have a captured value or ending index.
    """
    def __init__(self, start: int, this_frame: Frame | None, this_caller: Frame | None) -> None:
        super().__init__(this_frame, this_caller)
        self._start: int = start
    def is_open(self) -> bool:
        """Returns True, as this capture has been opened but not yet completed.

        Returns:
            True.
        """
        return True
    def start(self) -> int:
        """Returns the starting index of this capture, relative to the direction of matching.

        Returns:
            The starting index.
        """
        return self._start
class MissingCapture(Capture):
    """Represents a capture group that was never encountered during a pattern match.

    A ``MissingCapture`` indicates that the capture group was not
    reached during matching and therefore has no captured value or
    positional information.
    """
    def __init__(self, this_frame: Frame | None, this_caller: Frame | None) -> None:
        super().__init__(this_frame, this_caller)
    def is_missing(self) -> bool:
        """Returns True, as this capture was never encountered during matching.

        Returns:
            True.
        """
        return True
class Frame:
    """Represents a frame within the pattern matching execution.

    Frames form a parent-child hierarchy, allowing captures to be
    associated with the frame in which they were created and related
    to their calling frames.
    """
    def __init__(self, parent: Frame | None) -> None:
        self._parent: Frame | None = parent
    def get_parent(self, i: int) -> Frame | None:
        """Returns the ancestor frame at the specified number of levels above this frame.

        An index of ``0`` returns this frame, ``1`` returns its
        parent, and higher values continue traversing the parent hierarchy.

        Args:
            i: The number of levels to traverse.

        Returns:
            The frame at the specified level, or None if no such ancestor exists.
        """
        if i == 0: return self
        if self._parent is None: return None
        return self._parent.get_parent(i - 1)
@dataclass(frozen=True)
class Span:
    """Represents a range of character positions within a string.

    A ``Span`` is defined by its starting and ending indices,
    with the ending index exclusive.
    """
    start: int
    end: int
    def length(self) -> int:
        """Returns the length of this span.

        Returns:
            The difference between the ending and starting indices.
        """
        return self.end - self.start
    def contains(self, span: Span) -> bool:
        """Returns whether this span completely contains the specified span.

        Args:
            span: The span to check.

        Returns:
            True if the specified span is entirely contained within this span.
        """
        return self.start <= span.start and self.end >= span.end
    def overlaps(self, span: Span) -> bool:
        """Returns whether this span overlaps the specified span.

        Two spans overlap if they share at least one character position.
        Merely touching at an endpoint does not count as overlapping.

        Args:
            span: The span to check.

        Returns:
            True if the spans overlap.
        """
        return self.start < span.end and self.end > span.start
# endregion
# region Expressions
class _Expression(ABC):
    @abstractmethod
    def process(self, context: MatchContext, direction: bool, read: bool, flags: _Flags, caller: Frame | None, depth: int) -> bool: ...
    def copy(self, caller: Frame | None) -> _Expression: return self
    def delete(self) -> None: pass
    def reset(self) -> None: pass
class _ZeroWidth(_Expression, ABC): pass
class _Quantifier(_Expression, ABC): pass
class _Fuzzy(_Expression, ABC): pass
class _Group(_Expression):
    def __init__(self, exps: list[_Expression], flg: _Flags, is_capturing: bool, is_frame: bool, is_root: bool, is_static: bool, this_frame: Frame, this_caller: Frame | None) -> None:
        self.exps: list[_Expression] = exps
        self.flg: _Flags = flg
        self.is_capturing: bool = is_capturing
        self.is_frame: bool = is_frame
        self.is_root: bool = is_root
        self.is_static: bool = is_static
        self.this_frame: Frame = this_frame
        self.this_caller: Frame | None = this_caller
        self.is_parent: bool = False
        self.is_copy: bool = False
        self.start: int | None = None
        self.end: int | None = None
        self.match: str | None = None
        self.copies: list[_Group] | None = None
    def process(self, context: MatchContext, direction: bool, read: bool, flags: _Flags, caller: Frame | None, depth: int) -> bool:
        if not self.exps:
            if direction:
                self.start = context.pos
                self.end = context.pos
                self.match = ""
                return True
            else:
                self.start = None
                self.end = None
                self.match = None
                return False
        if direction:
            i: int = 0
            self.start = context.pos
        else: i = len(self.exps) - 1
        while True:
            context._tick()
            direction = self.exps[i if read else len(self.exps) - i - 1].process(context, direction, read, self.flg, self.this_frame, depth)
            i += 1 if direction else -1
            if i >= len(self.exps):
                self.end = context.pos
                self.match = context.string[min(self.start, self.end):max(self.start, self.end)]
                return True
            if i < 0:
                self.start = None
                self.end = None
                self.match = None
                return False
    def copy(self, caller: Frame | None) -> _Group:
        if self.is_static: return self
        self.is_parent = not self.is_copy
        if self.copies is None: self.copies = []
        # Spawns a sibling frame under the same parent so quantified copies stay peers rather than nesting.
        this_new_frame: Frame = Frame(caller) if self.is_frame else caller
        new_group: _Group = _Group([item.copy(this_new_frame) for item in self.exps], self.flg, self.is_capturing, self.is_frame, False, False, this_new_frame, caller)
        new_group.be_copy(self.copies)
        if self.is_capturing: self.copies.append(new_group)
        return new_group
    def be_copy(self, copies: list[_Group]) -> None:
        self.copies = copies
        self.is_copy = True
    def delete(self) -> None:
        if self.is_static: return
        if self.is_copy: self.copies.remove(self)
        for exp in self.exps: exp.delete()
        self.start = None
        self.end = None
        self.match = None
    def reset(self) -> None:
        self.copies = None
        self.is_parent = False
        self.is_copy = False
        self.start = None
        self.end = None
        self.match = None
        for exp in self.exps: exp.reset()
    def groups(self) -> GroupResult:
        if self.is_parent:
            result: list[Capture] = []
            if self.is_root: result.append(self.group())
            for copy_item in self.copies: result.append(copy_item.group())
            return GroupResult(result)
        return GroupResult([self.group()])
    def group(self) -> Capture:
        if self.start is None: return MissingCapture(self.this_frame, self.this_caller)
        if self.end is None: return OpenCapture(self.start, self.this_frame, self.this_caller)
        return CaptureResult(self.match, self.start, self.end, self.this_frame, self.this_caller)
class _AtomicGroup(_Expression):
    def __init__(self, exp: _Expression) -> None:
        self._exp: _Expression = exp
        self._store: int = 0
    def process(self, context: MatchContext, direction: bool, read: bool, flags: _Flags, caller: Frame | None, depth: int) -> bool:
        if direction: self._store = context.pos
        else:
            context.pos = self._store
            self._exp.delete()
            return False
        direction = self._exp.process(context, True, read, flags, caller, depth)
        return direction
    def copy(self, caller: Frame | None) -> _AtomicGroup:
        return _AtomicGroup(self._exp.copy(caller))
    def delete(self) -> None:
        self._exp.delete()
    def reset(self) -> None:
        self._exp.reset()
class _Lookahead(_ZeroWidth):
    def __init__(self, exp: _Group) -> None:
        self._exp: _Group = exp
    def process(self, context: MatchContext, direction: bool, read: bool, flags: _Flags, caller: Frame | None, depth: int) -> bool:
        if not direction:
            self._exp.delete()
            return False
        store: int = context.pos
        direction = self._exp.process(context, direction, True, flags, caller, depth)
        context.pos = store
        return direction
    def copy(self, caller: Frame | None) -> _Lookahead:
        return self if self._exp.is_static else _Lookahead(self._exp.copy(caller))
    def delete(self) -> None:
        self._exp.delete()
    def reset(self) -> None:
        self._exp.reset()
class _NegativeLookahead(_ZeroWidth):
    def __init__(self, exp: _Group) -> None:
        self._exp: _Group = exp
    def process(self, context: MatchContext, direction: bool, read: bool, flags: _Flags, caller: Frame | None, depth: int) -> bool:
        if not direction: return False
        store: int = context.pos
        direction = self._exp.process(context, direction, True, flags, caller, depth)
        context.pos = store
        self._exp.delete()
        return not direction
    # Intentionally omits copy(): negative lookarounds clean up immediately via delete() and are never backtracked into.
    def delete(self) -> None:
        self._exp.delete()
    def reset(self) -> None:
        self._exp.reset()
class _Lookbehind(_ZeroWidth):
    def __init__(self, exp: _Group) -> None:
        self._exp: _Group = exp
    def process(self, context: MatchContext, direction: bool, read: bool, flags: _Flags, caller: Frame | None, depth: int) -> bool:
        if not direction:
            self._exp.delete()
            return False
        store: int = context.pos
        direction = self._exp.process(context, direction, False, flags, caller, depth)
        context.pos = store
        return direction
    def copy(self, caller: Frame | None) -> _Lookbehind:
        return self if self._exp.is_static else _Lookbehind(self._exp.copy(caller))
    def delete(self) -> None:
        self._exp.delete()
    def reset(self) -> None:
        self._exp.reset()
class _NegativeLookbehind(_ZeroWidth):
    def __init__(self, exp: _Group) -> None:
        self._exp: _Group = exp
    def process(self, context: MatchContext, direction: bool, read: bool, flags: _Flags, caller: Frame | None, depth: int) -> bool:
        if not direction: return False
        store: int = context.pos
        direction = self._exp.process(context, direction, False, flags, caller, depth)
        context.pos = store
        self._exp.delete()
        return not direction
    # Intentionally omits copy(): negative lookarounds clean up immediately via delete() and are never backtracked into.
    def delete(self) -> None:
        self._exp.delete()
    def reset(self) -> None:
        self._exp.reset()
class _QuestionQuantifier(_Quantifier):
    def __init__(self, exp: _Expression, greedy: bool) -> None:
        self._exp: _Expression = exp
        self._state: bool = False
        self._last: bool = False
        self._greedy: bool = greedy
    def process(self, context: MatchContext, direction: bool, read: bool, flags: _Flags, caller: Frame | None, depth: int) -> bool:
        if direction:
            self._state = True
            self._last = True
            if not self._greedy: return True
        if not self._last: return False
        self._last = self._exp.process(context, self._state, read, flags, caller, depth)
        if not self._last and not self._greedy: return False
        self._state = False
        return True
    def copy(self, caller: Frame | None) -> _QuestionQuantifier:
        return _QuestionQuantifier(self._exp.copy(caller), self._greedy)
    def delete(self) -> None:
        self._exp.delete()
    def reset(self) -> None:
        self._exp.reset()
class _StarQuantifier(_Quantifier):
    def __init__(self, exp: _Expression, greedy: bool) -> None:
        self._exp: _Expression = exp
        self._exps: list[_Expression] | None = None
        self._greedy: bool = greedy
    def process(self, context: MatchContext, direction: bool, read: bool, flags: _Flags, caller: Frame | None, depth: int) -> bool:
        if direction:
            self._exps = []
            if not self._greedy: return True
        if not self._greedy: direction = True
        while True:
            context._tick()
            if direction: self._exps.append(self._exp.copy(caller))
            if len(self._exps) < 1: return False
            store: int = context.pos
            forward: bool = direction
            direction = self._exps[-1].process(context, direction, read, flags, caller, depth)
            if forward and direction and store == context.pos: raise RecExZeroWidthQuantifierLoopException()
            if not direction: self._exps.pop().delete()
            if direction != self._greedy: return True
    def copy(self, caller: Frame | None) -> _StarQuantifier:
        return _StarQuantifier(self._exp, self._greedy)
    def delete(self) -> None:
        if self._exps is not None:
            for exp in self._exps: exp.delete()
    def reset(self) -> None:
        self._exp.reset()
class _PlusQuantifier(_Quantifier):
    def __init__(self, exp: _Expression, greedy: bool) -> None:
        self._exp: _Expression = exp
        self._exps: list[_Expression] | None = None
        self._greedy: bool = greedy
    def process(self, context: MatchContext, direction: bool, read: bool, flags: _Flags, caller: Frame | None, depth: int) -> bool:
        if direction: self._exps = []
        if not self._greedy: direction = True
        while True:
            context._tick()
            if direction: self._exps.append(self._exp.copy(caller))
            store: int = context.pos
            forward: bool = direction
            direction = self._exps[-1].process(context, direction, read, flags, caller, depth)
            if forward and direction and store == context.pos: raise RecExZeroWidthQuantifierLoopException()
            if not direction: self._exps.pop().delete()
            if len(self._exps) < 1: return False
            if direction != self._greedy: return True
    def copy(self, caller: Frame | None) -> _PlusQuantifier:
        return _PlusQuantifier(self._exp, self._greedy)
    def delete(self) -> None:
        if self._exps is not None:
            for exp in self._exps: exp.delete()
    def reset(self) -> None:
        self._exp.reset()
class _ExplicitQuantifier(_Quantifier):
    def __init__(self, exp: _Expression, greedy: bool, ranges: list[_RangeElement]) -> None:
        self._exp: _Expression = exp
        self._exps: list[_Expression] | None = None
        self._greedy: bool = greedy
        self._ranges: list[_RangeElement] = ranges
        self._max: int = self._get_max()
    def process(self, context: MatchContext, direction: bool, read: bool, flags: _Flags, caller: Frame | None, depth: int) -> bool:
        if direction:
            self._exps = []
            if not self._greedy and self._valid(0): return True
            if self._max == 0: return True
        if not self._greedy and (self._max == -1 or len(self._exps) < self._max): direction = True
        while True:
            context._tick()
            if direction: self._exps.append(self._exp.copy(caller))
            # Guard also catches backtracking (`direction == False`) into zero-length matches such as `{0}` when `_exps` is empty.
            if len(self._exps) < 1: return False
            store: int = context.pos
            forward: bool = direction
            direction = self._exps[-1].process(context, direction, read, flags, caller, depth)
            if forward and direction and store == context.pos: raise RecExZeroWidthQuantifierLoopException()
            if not direction: self._exps.pop().delete()
            if len(self._exps) >= self._max and self._max != -1: return True
            if direction != self._greedy and self._valid(len(self._exps)): return True
    def copy(self, caller: Frame | None) -> _ExplicitQuantifier:
        return _ExplicitQuantifier(self._exp, self._greedy, self._ranges)
    def delete(self) -> None:
        if self._exps is not None:
            for exp in self._exps: exp.delete()
    def reset(self) -> None:
        self._exp.reset()
    def _get_max(self) -> int:
        highest: int = 0
        for rng in self._ranges:
            m: int = rng.max()
            if m == -1: return -1
            if m > highest: highest = m
        return highest
    def _valid(self, n: int) -> bool:
        for rng in self._ranges:
            if rng.overlaps(n, n): return True
        return False
class _FunctionCall(_Expression):
    def __init__(self, name: Any) -> None:
        self._name: Any = name
        self._store: int = 0
    def process(self, context: MatchContext, direction: bool, read: bool, flags: _Flags, caller: Frame | None, depth: int) -> bool:
        if not direction:
            context.pos = self._store
            return False
        self._store = context.pos
        context._prepare_function(read, flags, caller, depth)
        match: str | None = context.funcs[self._name](context)
        context._tick()
        if match is None: return False
        look_left: int = self._store if read else self._store - len(match)
        look_right: int = self._store if not read else self._store + len(match)
        if look_left < 0 or look_right > len(context.string): return False
        if context.string.startswith(match, look_left) or (flags.flagged("I") and _equals_ignore_case(context.string[look_left:look_right], match)):
            context.pos += len(match) * (1 if read else -1)
            return True
        return False
class _SubroutineDefinition(_ZeroWidth):
    def process(self, context: MatchContext, direction: bool, read: bool, flags: _Flags, caller: Frame | None, depth: int) -> bool:
        return direction
class _SubroutineCall(_Expression):
    def __init__(self, name: Any) -> None:
        self._name: Any = name
        self._exp: _Expression | None = None
    def process(self, context: MatchContext, direction: bool, read: bool, flags: _Flags, caller: Frame | None, depth: int) -> bool:
        context._depth_check(depth)
        context._tick()
        if direction: self._exp = context.subroutines[self._name].copy(caller)
        direction = self._exp.process(context, direction, read, flags, caller, depth + 1)
        if direction: return True
        self._exp.delete()
        self._exp = None
        return False
    def copy(self, caller: Frame | None) -> _SubroutineCall:
        return _SubroutineCall(self._name)
class _BackReference(_Expression):
    def __init__(self, name: Any, idx: int, frame_depth: int) -> None:
        self._name: Any = name
        self._idx: int = idx
        self._frame_depth: int = frame_depth
        self._store: int = 0
    def process(self, context: MatchContext, direction: bool, read: bool, flags: _Flags, caller: Frame | None, depth: int) -> bool:
        if not direction:
            context.pos = self._store
            return False
        self._store = context.pos
        captured: GroupResult = context.captures[self._name].groups()
        gr: Capture
        # frame_depth == 0 is unfiltered; 1 caret (&^) targets the current frame (depth 0), 2 (&^^) targets parent (depth 1), etc.
        if self._frame_depth == 0:
            gr = captured.capture(self._idx)
        else:
            i: int = self._idx
            frame_filter: Frame | None = caller.get_parent(self._frame_depth - 1) if caller is not None else None
            if frame_filter is None: return False
            while True:
                if not captured._in_bounds(i): return False
                gr = captured.capture(i)
                if gr.was_called_by(frame_filter): break
                i += 1 if self._idx >= 0 else -1
        if not isinstance(gr, CaptureResult): return False
        match: str = gr.value()
        look_left: int = self._store if read else self._store - len(match)
        look_right: int = self._store if not read else self._store + len(match)
        if look_left < 0 or look_right > len(context.string): return False
        if context.string.startswith(match, look_left) or (flags.flagged("I") and _equals_ignore_case(context.string[look_left:look_right], match)):
            context.pos += len(match) * (1 if read else -1)
            return True
        return False
    def copy(self, caller: Frame | None) -> _BackReference:
        return _BackReference(self._name, self._idx, self._frame_depth)
class _Alteration(_Expression):
    def __init__(self, exps: list[_Group]) -> None:
        self._exps: list[_Group] = exps
        self._i: int = 0
    def process(self, context: MatchContext, direction: bool, read: bool, flags: _Flags, caller: Frame | None, depth: int) -> bool:
        if direction: self._i = 0
        while True:
            direction = self._exps[self._i].process(context, direction, read, flags, caller, depth)
            if direction: return True
            direction = True
            self._i += 1
            if self._i >= len(self._exps): return False
    def copy(self, caller: Frame | None) -> _Alteration:
        return _Alteration([item.copy(caller) for item in self._exps])
    def delete(self) -> None:
        for exp in self._exps: exp.delete()
    def reset(self) -> None:
        for exp in self._exps: exp.reset()
class _CharacterClass(_Expression):
    def __init__(self, exps: list[_Expression], invert: bool) -> None:
        self._exps: list[_Expression] = exps
        self._invert: bool = invert
    def process(self, context: MatchContext, direction: bool, read: bool, flags: _Flags, caller: Frame | None, depth: int) -> bool:
        # Backtracking (!direction) is only invoked after a successful forward match, so context.pos
        # is guaranteed to have a consumed character immediately behind it in the `read` direction.
        if not direction:
            context.pos -= 1 if read else -1
            return False
        i: int = 0
        if self._invert and context.pos - (0 if read else 1) >= len(context.string): return False
        if self._invert and context.pos - (0 if read else 1) < 0: return False
        store: int = context.pos
        while True:
            direction = self._exps[i].process(context, direction, read, flags, caller, depth)
            if self._invert:
                self._exps[i].delete()
                context.pos = store
            if direction: return not self._invert
            direction = True
            i += 1
            if i >= len(self._exps):
                if self._invert: context.pos += 1 if read else -1
                return self._invert
    def copy(self, caller: Frame | None) -> _CharacterClass:
        return _CharacterClass([item.copy(caller) for item in self._exps], self._invert)
    def delete(self) -> None:
        for exp in self._exps: exp.delete()
    def reset(self) -> None:
        for exp in self._exps: exp.reset()
class _StartAnchor(_ZeroWidth):
    def __init__(self) -> None:
        pass
    def process(self, context: MatchContext, direction: bool, read: bool, flags: _Flags, caller: Frame | None, depth: int) -> bool:
        if not direction: return False
        if context.pos == 0: return True
        if flags.flagged("M") and _VerticalWhitespace.matches(context.string[context.pos - 1], flags): return True
        return False
class _EndAnchor(_ZeroWidth):
    def __init__(self) -> None:
        pass
    def process(self, context: MatchContext, direction: bool, read: bool, flags: _Flags, caller: Frame | None, depth: int) -> bool:
        if not direction: return False
        if context.pos == len(context.string): return True
        if flags.flagged("M") and _VerticalWhitespace.matches(context.string[context.pos], flags): return True
        return False
class _AbsoluteStart(_ZeroWidth):
    def __init__(self, strict: bool) -> None:
        self._strict: bool = strict
    def process(self, context: MatchContext, direction: bool, read: bool, flags: _Flags, caller: Frame | None, depth: int) -> bool:
        if not direction: return False
        p: int = context.pos
        while True:
            if p == 0: return True
            if self._strict: return False
            c: str = context.string[p - 1]
            if not _VerticalWhitespace.matches(c, flags): return False
            p -= 1
class _AbsoluteEnd(_ZeroWidth):
    def __init__(self, strict: bool) -> None:
        self._strict: bool = strict
    def process(self, context: MatchContext, direction: bool, read: bool, flags: _Flags, caller: Frame | None, depth: int) -> bool:
        if not direction: return False
        p: int = context.pos
        while True:
            if p == len(context.string): return True
            if self._strict: return False
            c: str = context.string[p]
            if not _VerticalWhitespace.matches(c, flags): return False
            p += 1
class _WordBoundary(_ZeroWidth):
    def __init__(self, invert: bool) -> None:
        self._invert: bool = invert
    def process(self, context: MatchContext, direction: bool, read: bool, flags: _Flags, caller: Frame | None, depth: int) -> bool:
        if not direction: return False
        left: bool = context.pos > 0 and _Word.matches(context.string[context.pos - 1], flags)
        right: bool = context.pos < len(context.string) and _Word.matches(context.string[context.pos], flags)
        return (left != right) != self._invert
class _Dot(_Fuzzy):
    def __init__(self) -> None:
        pass
    def process(self, context: MatchContext, direction: bool, read: bool, flags: _Flags, caller: Frame | None, depth: int) -> bool:
        if not direction:
            context.pos -= 1 if read else -1
            return False
        if context.pos - (0 if read else 1) >= len(context.string): return False
        if context.pos - (0 if read else 1) < 0: return False
        c: str = context.string[context.pos if read else context.pos - 1]
        if self.matches(c, flags):
            context.pos += 1 if read else -1
            return True
        return False
    @staticmethod
    def matches(c: str, flags: _Flags) -> bool:
        return c not in ("\n", "\r", "\x85", "\u2028", "\u2029") or flags.flagged("S")
class _Digit(_Fuzzy):
    def __init__(self, invert: bool) -> None:
        self._invert: bool = invert
    def process(self, context: MatchContext, direction: bool, read: bool, flags: _Flags, caller: Frame | None, depth: int) -> bool:
        if not direction:
            context.pos -= 1 if read else -1
            return False
        if context.pos - (0 if read else 1) >= len(context.string): return False
        if context.pos - (0 if read else 1) < 0: return False
        c: str = context.string[context.pos if read else context.pos - 1]
        if self.matches(c, flags) != self._invert:
            context.pos += 1 if read else -1
            return True
        return False
    @staticmethod
    def matches(c: str, flags: _Flags) -> bool:
        return c.isdigit() if flags.flagged("U") else ("0" <= c <= "9")
class _Word(_Fuzzy):
    def __init__(self, invert: bool) -> None:
        self._invert: bool = invert
    def process(self, context: MatchContext, direction: bool, read: bool, flags: _Flags, caller: Frame | None, depth: int) -> bool:
        if not direction:
            context.pos -= 1 if read else -1
            return False
        if context.pos - (0 if read else 1) >= len(context.string): return False
        if context.pos - (0 if read else 1) < 0: return False
        c: str = context.string[context.pos if read else context.pos - 1]
        if self.matches(c, flags) != self._invert:
            context.pos += 1 if read else -1
            return True
        return False
    @staticmethod
    def matches(c: str, flags: _Flags) -> bool:
        if flags.flagged("U"):
            return c.isalpha() or c.isdigit() or unicodedata.category(c) in ("Mn", "Mc", "Me", "Pc") or c in ("\u200c", "\u200d")
        return ("A" <= c <= "Z") or ("a" <= c <= "z") or ("0" <= c <= "9") or c == "_"
class _Whitespace(_Fuzzy):
    def __init__(self, invert: bool) -> None:
        self._invert: bool = invert
    def process(self, context: MatchContext, direction: bool, read: bool, flags: _Flags, caller: Frame | None, depth: int) -> bool:
        if not direction:
            context.pos -= 1 if read else -1
            return False
        if context.pos - (0 if read else 1) >= len(context.string): return False
        if context.pos - (0 if read else 1) < 0: return False
        c: str = context.string[context.pos if read else context.pos - 1]
        if self.matches(c, flags) != self._invert:
            context.pos += 1 if read else -1
            return True
        return False
    @staticmethod
    def matches(c: str, flags: _Flags) -> bool:
        if flags.flagged("U"):
            return c.isspace() or unicodedata.category(c) in ("Zs", "Zl", "Zp") or c == "\x85"
        return c in (" ", "\t", "\n", "\v", "\f", "\r")
class _HorizontalWhitespace(_Fuzzy):
    def __init__(self, invert: bool) -> None:
        self._invert: bool = invert
    def process(self, context: MatchContext, direction: bool, read: bool, flags: _Flags, caller: Frame | None, depth: int) -> bool:
        if not direction:
            context.pos -= 1 if read else -1
            return False
        if context.pos - (0 if read else 1) >= len(context.string): return False
        if context.pos - (0 if read else 1) < 0: return False
        c: str = context.string[context.pos if read else context.pos - 1]
        if self.matches(c, flags) != self._invert:
            context.pos += 1 if read else -1
            return True
        return False
    @staticmethod
    def matches(c: str, flags: _Flags) -> bool:
        return (unicodedata.category(c) == "Zs" or c == "\t") if flags.flagged("U") else (c in (" ", "\t"))
class _VerticalWhitespace(_Fuzzy):
    def __init__(self, invert: bool) -> None:
        self._invert: bool = invert
    def process(self, context: MatchContext, direction: bool, read: bool, flags: _Flags, caller: Frame | None, depth: int) -> bool:
        if not direction:
            context.pos -= 1 if read else -1
            return False
        if context.pos - (0 if read else 1) >= len(context.string): return False
        if context.pos - (0 if read else 1) < 0: return False
        c: str = context.string[context.pos if read else context.pos - 1]
        if self.matches(c, flags) != self._invert:
            context.pos += 1 if read else -1
            return True
        return False
    @staticmethod
    def matches(c: str, flags: _Flags) -> bool:
        return c in ("\n", "\v", "\f", "\r", "\x85", "\u2028", "\u2029") if flags.flagged("U") else c in ("\n", "\v", "\f", "\r")
class _Literal(_Expression):
    def __init__(self, value: str) -> None:
        self._value: str = value
    def process(self, context: MatchContext, direction: bool, read: bool, flags: _Flags, caller: Frame | None, depth: int) -> bool:
        if not direction:
            context.pos -= 1 if read else -1
            return False
        if context.pos - (0 if read else 1) >= len(context.string): return False
        if context.pos - (0 if read else 1) < 0: return False
        c: str = context.string[context.pos if read else context.pos - 1]
        if c == self._value:
            context.pos += 1 if read else -1
            return True
        if flags.flagged("I") and _equals_ignore_case(c, self._value):
            context.pos += 1 if read else -1
            return True
        return False
    def get_value(self) -> str:
        return self._value
class _CharacterRange(_Fuzzy):
    def __init__(self, start: str) -> None:
        self.start: str = start
        self.end: str = ""
    def finish(self, end: str) -> None:
        self.end = end
    def process(self, context: MatchContext, direction: bool, read: bool, flags: _Flags, caller: Frame | None, depth: int) -> bool:
        if not direction:
            context.pos -= 1 if read else -1
            return False
        if context.pos - (0 if read else 1) >= len(context.string): return False
        if context.pos - (0 if read else 1) < 0: return False
        c: str = context.string[context.pos if read else context.pos - 1]
        if self.start <= c <= self.end:
            context.pos += 1 if read else -1
            return True
        if flags.flagged("I"):
            c_lower: str = s if len(s := c.lower()) == 1 else c
            c_upper: str = s if len(s := c.upper()) == 1 else c
            s_lower: str = self.start.lower()
            s_upper: str = self.start.upper()
            e_lower: str = self.end.lower()
            e_upper: str = self.end.upper()
            if (s_lower <= c_lower <= e_lower) or (s_upper <= c_upper <= e_upper):
                context.pos += 1 if read else -1
                return True
        return False
# For Explicit quantifiers
class _RangeElement(ABC):
    @abstractmethod
    def overlaps(self, start: int, end: int) -> bool: ...
    @abstractmethod
    def max(self) -> int: ...
    @abstractmethod
    def get_pos(self) -> int: ...
    @abstractmethod
    def get_len(self) -> int: ...
class _RangeValue(_RangeElement):
    def __init__(self, value: int, pos: int, length: int) -> None:
        self._value: int = value
        self._pos: int = pos
        self._len: int = length
    def overlaps(self, start: int, end: int) -> bool:
        return (start == -1 or start <= self._value) and (end == -1 or end >= self._value)
    def max(self) -> int:
        return self._value
    def get_pos(self) -> int:
        return self._pos
    def get_len(self) -> int:
        return self._len
class _RangeInterval(_RangeElement):
    def __init__(self, start: int, end: int, pos: int, length: int) -> None:
        self._start: int = start
        self._end: int = end
        self._pos: int = pos
        self._len: int = length
    def overlaps(self, start: int, end: int) -> bool:
        return (self._end == -1 or start == -1 or start <= self._end) and (end == -1 or self._start == -1 or end >= self._start)
    def max(self) -> int:
        return self._end
    def get_pos(self) -> int:
        return self._pos
    def get_len(self) -> int:
        return self._len
# endregion
# region Parts
class _Part(ABC):
    @abstractmethod
    def process(self, result: MatchResult) -> str | None: ...
class _PartGroup(_Part, ABC): pass
class _Text(_Part):
    def __init__(self, c: str) -> None:
        self._text: str = c
    def push(self, c: str) -> None:
        self._text += c
    def process(self, result: MatchResult) -> str:
        return self._text
class _ReplacementGroup(_PartGroup):
    def __init__(self, parts: list[_Part]) -> None:
        self._parts: list[_Part] = parts
    def process(self, result: MatchResult) -> str:
        return "".join(val for item in self._parts if (val := item.process(result)) is not None)
class _UpperCasingGroup(_PartGroup):
    def __init__(self, group: _ReplacementGroup) -> None:
        self._group: _ReplacementGroup = group
    def process(self, result: MatchResult) -> str:
        return self._group.process(result).upper()
class _LowerCasingGroup(_PartGroup):
    def __init__(self, group: _ReplacementGroup) -> None:
        self._group: _ReplacementGroup = group
    def process(self, result: MatchResult) -> str:
        return self._group.process(result).lower()
class _ReversingGroup(_PartGroup):
    def __init__(self, group: _ReplacementGroup) -> None:
        self._group: _ReplacementGroup = group
    def process(self, result: MatchResult) -> str:
        return self._group.process(result)[::-1]
class _IfElseBlock(_Part):
    def __init__(self) -> None:
        self._conditions: list[_ReferenceCheck] = []
        self._groups: list[_PartGroup] = []
        self._next: bool = True
    def push_group(self, group: _PartGroup) -> _IfElseBlock:
        self._groups.append(group)
        self._next = False
        return self
    def push_condition(self, condition: _ReferenceCheck) -> _IfElseBlock:
        self._conditions.append(condition)
        self._next = True
        return self
    def group_next(self) -> bool:
        return self._next
    def condition_next(self) -> bool:
        return not self._next
    def process(self, result: MatchResult) -> str | None:
        # Postfix conditional chain (`(then1)?<cond1>(then2)?<cond2>(else)`): each condition follows its branch, so `len(_groups)` is always `len(_conditions)` or `len(_conditions) + 1`.
        for i, cond in enumerate(self._conditions):
            if cond.check(result): return self._groups[i].process(result)
        if len(self._conditions) < len(self._groups): return self._groups[-1].process(result)
        return None
class _Reference(_Part):
    def __init__(self, name: Any, idx: int) -> None:
        self._name: Any = name
        self._idx: int = idx
    def process(self, result: MatchResult) -> str | None:
        return result.group(self._name).capture(self._idx).value()
# For IfElseBlock
class _ReferenceCheck:
    def __init__(self, name: Any, idx: int) -> None:
        self._name: Any = name
        self._idx: int = idx
    def check(self, result: MatchResult) -> bool:
        return result.group(self._name).capture(self._idx).is_captured()
# endregion
# region Exceptions
class RecExException(RuntimeError, ABC):
    def __init__(self, message: str) -> None:
        super().__init__("\n" + message)
    @staticmethod
    def _clamp(l: int, m: int, h: int) -> int:
        return min(max(l, m), h)
    @staticmethod
    def _to_ascii_safe(text: str) -> str:
        utf8: bytes = text.encode("utf-8")
        sb: list[str] = []
        for u in utf8:
            match u:
                case 10: sb.append("\\n")   # '\n'
                case 13: sb.append("\\r")   # '\r'
                case 9: sb.append("\\t")    # '\t'
                case 12: sb.append("\\f")   # '\f'
                case 0: sb.append("\\0")    # '\0'
                case _:
                    if unicodedata.category(chr(u)) == "Cc": continue
                    sb.append(chr(u))
        return "".join(sb)
    @classmethod
    def _adjust_position(cls, original: str, pos: int) -> int:
        return len(cls._to_ascii_safe(original[:pos]))
    @classmethod
    def _with_context_pointer(cls, string: str, pointer: int) -> str:
        w: int = ERROR_CONTEXT_WIDTH

        p: int = cls._adjust_position(string, pointer)

        string = cls._to_ascii_safe(string) + " "
        l: int = len(string)

        pm: int = cls._clamp(0, p, l)
        pl: int = cls._clamp(0, p - w, l)
        ph: int = cls._clamp(0, p + w + 1, l)

        udl: str = "..." if 3 < pl else string[:pl]
        upl: str = string[pl:pm]
        upm: str = string[pm:cls._clamp(pl, pm + 1, ph)]
        uph: str = string[cls._clamp(pl, pm + 1, ph):ph]
        udh: str = "..." if ph + 3 < l else string[ph:l]

        ddl: str = " " * len(udl)
        dpl: str = " " * len(upl)
        dpm: str = "^" * len(upm)
        dph: str = " " * len(uph)
        ddh: str = " " * len(udh)

        upper: str = udl + upl + upm + uph + udh
        lower: str = ddl + dpl + dpm + dph + ddh

        return upper + "\n" + lower
    @classmethod
    def _with_context_range(cls, string: str, range_start: int, range_end: int) -> str:
        w: int = ERROR_CONTEXT_WIDTH

        s: int = cls._adjust_position(string, range_start)
        e: int = cls._adjust_position(string, range_end)

        string = cls._to_ascii_safe(string) + " "
        l: int = len(string)

        rs: int = cls._clamp(0, s, l)
        re: int = cls._clamp(rs, e, l)

        rsl: int = cls._clamp(0, rs - w, rs)
        rsh: int = cls._clamp(rs, rs + w, re)
        rel: int = cls._clamp(rsh, re - w, re)
        reh: int = cls._clamp(re, re + w, l)

        udl: str = "..." if 3 < rsl else string[:rsl]
        url: str = string[rsl:rs]
        urh: str = string[rs:rsh]
        udm: str = "..." if rsh + 3 < rel else string[rsh:rel]
        uel: str = string[rel:re]
        ueh: str = string[re:reh]
        udh: str = "..." if reh + 3 < l else string[reh:l]

        ddl: str = " " * len(udl)
        drl: str = " " * len(url)
        drh: str = "~" * len(urh)
        ddm: str = "~" * len(udm)
        del_: str = "~" * len(uel)
        deh: str = " " * len(ueh)
        ddh: str = " " * len(udh)

        upper: str = udl + url + urh + udm + uel + ueh + udh
        lower: str = ddl + drl + drh + ddm + del_ + deh + ddh

        return upper + "\n" + lower
    @classmethod
    def _with_context_pointer_range(cls, string: str, pointer: int, range_start: int, range_end: int) -> str:
        w: int = ERROR_CONTEXT_WIDTH

        p: int = cls._adjust_position(string, pointer)
        s: int = cls._adjust_position(string, range_start)
        e: int = cls._adjust_position(string, range_end)

        string = cls._to_ascii_safe(string) + " "
        l: int = len(string)

        psm: int = cls._clamp(0, p, s)
        psa: int = cls._clamp(0, p + 1, s)
        psl: int = cls._clamp(0, psm - w, psm)
        psh: int = cls._clamp(0, psa + w, s)
        rsm: int = cls._clamp(0, s, e)
        rsa: int = cls._clamp(0, s + (1 if p != s else 0), e)
        rem: int = cls._clamp(s, e + (1 if p == e else 0), l)
        rea: int = cls._clamp(s, e + 1, l)
        pmm: int = cls._clamp(rsa, p, e)
        pml: int = cls._clamp(rsa, pmm - w, pmm)
        rsh: int = cls._clamp(rsa, rsa + w, pml)
        rsl: int = cls._clamp(rsh, rsm - w, rsm)
        pma: int = cls._clamp(pmm, p + 1, rem)
        pmh: int = cls._clamp(pma, pma + w, rem)
        rel: int = cls._clamp(pmh, rem - w, rem)
        pem: int = cls._clamp(e + 1, p, l)
        pel: int = cls._clamp(rea, pem - w, pem)
        pea: int = cls._clamp(pem, p + 1, l)
        peh: int = cls._clamp(pea, pea + w, l)
        reh: int = cls._clamp(rea, rea + w, pel)

        udll: str = "..." if 3 < psl else string[:psl]
        upsl: str = string[psl:psm]
        upsm: str = string[psm:psa]
        upsh: str = string[psa:psh]
        udlh: str = "..." if psh + 3 < rsl else string[psh:rsl]
        ursl: str = string[rsl:rsm]
        ursm: str = string[rsm:rsa]
        ursh: str = string[rsa:rsh]
        udml: str = "..." if rsh + 3 < pml else string[rsh:pml]
        upml: str = string[pml:pmm]
        upmm: str = string[pmm:pma]
        upmh: str = string[pma:pmh]
        udmh: str = "..." if pmh + 3 < rel else string[pmh:rel]
        urel: str = string[rel:rem]
        urem: str = string[rem:rea]
        ureh: str = string[rea:reh]
        udhl: str = "..." if reh + 3 < pel else string[reh:pel]
        upel: str = string[pel:pem]
        upem: str = string[pem:pea]
        upeh: str = string[pea:peh]
        udhh: str = "..." if peh + 3 < l else string[peh:l]

        ddll: str = " " * len(udll)
        dpsl: str = " " * len(upsl)
        dpsm: str = "^" * len(upsm)
        dpsh: str = " " * len(upsh)
        ddlh: str = " " * len(udlh)
        drsl: str = " " * len(ursl)
        drsm: str = "~" * len(ursm)
        drsh: str = "~" * len(ursh)
        ddml: str = "~" * len(udml)
        dpml: str = "~" * len(upml)
        dpmm: str = "^" * len(upmm)
        dpmh: str = "~" * len(upmh)
        ddmh: str = "~" * len(udmh)
        drel: str = "~" * len(urel)
        drem: str = "~" * len(urem)
        dreh: str = " " * len(ureh)
        ddhl: str = " " * len(udhl)
        dpel: str = " " * len(upel)
        dpem: str = "^" * len(upem)
        dpeh: str = " " * len(upeh)
        ddhh: str = " " * len(udhh)

        upper: str = udll + upsl + upsm + upsh + udlh + ursl + ursm + ursh + udml + upml + upmm + upmh + udmh + urel + urem + ureh + udhl + upel + upem + upeh + udhh
        lower: str = ddll + dpsl + dpsm + dpsh + ddlh + drsl + drsm + drsh + ddml + dpml + dpmm + dpmh + ddmh + drel + drem + dreh + ddhl + dpel + dpem + dpeh + ddhh

        return upper + "\n" + lower
    @classmethod
    def _with_context_range_range(cls, string: str, range_start1: int, range_end1: int, range_start2: int, range_end2: int) -> str:
        w: int = ERROR_CONTEXT_WIDTH

        a1: int = cls._adjust_position(string, range_start1)
        b1: int = cls._adjust_position(string, range_end1)
        a2: int = cls._adjust_position(string, range_start2)
        b2: int = cls._adjust_position(string, range_end2)

        string = cls._to_ascii_safe(string) + " "
        l: int = len(string)

        l1: int = cls._clamp(0, a1 - w, a1)
        h1: int = cls._clamp(b1, b1 + w, a2)
        l2: int = cls._clamp(h1, a2 - w, a2)
        h2: int = cls._clamp(b2, b2 + w, l)

        udl: str = "..." if 3 < l1 else string[:l1]
        upl: str = string[l1:a1]
        ur1: str = string[a1:b1]
        u1h: str = string[b1:h1]
        udm: str = "..." if h1 + 3 < l2 else string[h1:l2]
        u2l: str = string[l2:a2]
        ur2: str = string[a2:b2]
        uph: str = string[b2:h2]
        udh: str = "..." if h2 + 3 < l else string[h2:l]

        ddl: str = " " * len(udl)
        dpl: str = " " * len(upl)
        dr1: str = "~" * len(ur1)
        d1h: str = " " * len(u1h)
        ddm: str = " " * len(udm)
        d2l: str = " " * len(u2l)
        dr2: str = "~" * len(ur2)
        dph: str = " " * len(uph)
        ddh: str = " " * len(udh)

        upper: str = udl + upl + ur1 + u1h + udm + u2l + ur2 + uph + udh
        lower: str = ddl + dpl + dr1 + d1h + ddm + d2l + dr2 + dph + ddh

        return upper + "\n" + lower
# region Base Exception Classes
class RecExConfigurationException(RecExException, ABC):
    def __init__(self, message: str) -> None:
        super().__init__(message)
# region Configuration Exceptions
class RecExInvalidFlagException(RecExConfigurationException):
    def __init__(self, flags: str, pos: int) -> None:
        super().__init__("Invalid flag at:\n" + self._with_context_pointer(flags, pos))
class RecExPatternFrozenException(RecExConfigurationException):
    def __init__(self) -> None:
        super().__init__("Pattern is frozen; functions cannot be modified after first match.")
# endregion
class RecExCompilerException(RecExException, ABC):
    def __init__(self, message: str, context: str) -> None:
        super().__init__(message + "\n" + context)
# region Compiler Exceptions
class RecExPatternCompilerException(RecExCompilerException, ABC):
    def __init__(self, message: str, context: str) -> None:
        super().__init__(message, context)
# region Pattern Compiler Exceptions
class RecExUnopenedNameException(RecExPatternCompilerException):
    def __init__(self, expression: str, pos: int) -> None:
        super().__init__(
            "Unopened reference name at:",
            self._with_context_pointer(expression, pos),
        )
class RecExInvalidNameStartException(RecExPatternCompilerException):
    def __init__(self, expression: str, pos: int) -> None:
        super().__init__(
            "Invalid name start at:",
            self._with_context_pointer(expression, pos),
        )
class RecExPatternReferenceException(RecExPatternCompilerException, ABC):
    def __init__(self, message: str, context: str) -> None:
        super().__init__(message, context)
# region Pattern Reference Exceptions
class RecExFunctionCallException(RecExPatternReferenceException, ABC):
    def __init__(self, message: str, context: str) -> None:
        super().__init__(message, context)
# region Function Call Exceptions
class RecExUnknownFunctionException(RecExFunctionCallException):
    def __init__(self, expression: str, range_start: int, range_end: int) -> None:
        super().__init__(
            "Unknown function referenced at:",
            self._with_context_range(expression, range_start, range_end),
        )
# endregion
class RecExSubroutineCallException(RecExPatternReferenceException, ABC):
    def __init__(self, message: str, context: str) -> None:
        super().__init__(message, context)
# region Subroutine Call Exceptions
class RecExUnknownSubroutineException(RecExSubroutineCallException):
    def __init__(self, expression: str, range_start: int, range_end: int) -> None:
        super().__init__(
            "Unknown subroutine referenced at:",
            self._with_context_range(expression, range_start, range_end),
        )
# endregion
class RecExBackReferenceException(RecExPatternReferenceException, ABC):
    def __init__(self, message: str, context: str) -> None:
        super().__init__(message, context)
# region Back-Reference Exceptions
class RecExUnclosedBackReferenceIndexException(RecExBackReferenceException):
    def __init__(self, expression: str, range_start: int, pointer: int) -> None:
        super().__init__(
            "Unclosed back-reference index at:",
            self._with_context_pointer_range(expression, pointer, range_start, pointer),
        )
class RecExInvalidCharacterInBackReferenceIndexException(RecExBackReferenceException):
    def __init__(self, expression: str, range_start: int, range_end: int) -> None:
        super().__init__(
            "Invalid character in back-reference index at:",
            self._with_context_pointer_range(expression, range_end, range_start, range_end),
        )
class RecExMissingBackReferenceIndexException(RecExBackReferenceException):
    def __init__(self, expression: str, range_start: int, range_end: int) -> None:
        super().__init__(
            "Missing back-reference index at:",
            self._with_context_pointer_range(expression, range_end, range_start, range_end),
        )
class RecExBackReferenceIndexOverflowException(RecExBackReferenceException):
    def __init__(self, expression: str, range_start: int, range_end: int) -> None:
        super().__init__(
            "Back-reference index integer overflow at:",
            self._with_context_range(expression, range_start, range_end),
        )
# endregion
# endregion
class RecExQuantifierException(RecExPatternCompilerException, ABC):
    def __init__(self, message: str, context: str) -> None:
        super().__init__(message, context)
# region Quantifier Exceptions
class RecExInvalidQuantifierException(RecExQuantifierException, ABC):
    def __init__(self, message: str, context: str) -> None:
        super().__init__(message, context)
# region Invalid Quantifier Exceptions
class RecExQuantifierNoTargetException(RecExInvalidQuantifierException):
    def __init__(self, expression: str, pos: int) -> None:
        super().__init__(
            "Quantifier missing preceding expression at:",
            self._with_context_pointer(expression, pos),
        )
class RecExQuantifiedSubroutineDefinitionException(RecExInvalidQuantifierException):
    def __init__(self, expression: str, pos: int) -> None:
        super().__init__(
            "Invalid quantifier on subroutine definition at:",
            self._with_context_pointer(expression, pos),
        )
class RecExQuantifiedZeroWidthTargetException(RecExInvalidQuantifierException):
    def __init__(self, expression: str, pos: int) -> None:
        super().__init__(
            "Invalid quantifier on zero-width target at:",
            self._with_context_pointer(expression, pos),
        )
class RecExDoubleQuantifierException(RecExInvalidQuantifierException):
    def __init__(self, expression: str, pos: int) -> None:
        super().__init__(
            "Invalid quantifier on quantifier target at:",
            self._with_context_pointer(expression, pos),
        )
# endregion
class RecExExplicitQuantifierException(RecExQuantifierException, ABC):
    def __init__(self, message: str, context: str) -> None:
        super().__init__(message, context)
# region Explicit Quantifier Exceptions
class RecExUnopenedExplicitQuantifierException(RecExExplicitQuantifierException):
    def __init__(self, expression: str, pos: int) -> None:
        super().__init__(
            "Unopened explicit quantifier at:",
            self._with_context_pointer(expression, pos),
        )
class RecExUnclosedExplicitQuantifierException(RecExExplicitQuantifierException):
    def __init__(self, expression: str, range_start: int, range_end: int) -> None:
        super().__init__(
            "Unclosed explicit quantifier at:",
            self._with_context_pointer_range(expression, range_end, range_start, range_end),
        )
class RecExInvalidCharacterInExplicitQuantifierException(RecExExplicitQuantifierException):
    def __init__(self, expression: str, range_start: int, range_end: int) -> None:
        super().__init__(
            "Invalid character in explicit quantifier at:",
            self._with_context_pointer_range(expression, range_end, range_start, range_end),
        )
class RecExBlankExplicitQuantifierException(RecExExplicitQuantifierException):
    def __init__(self, expression: str, range_start: int, range_end: int) -> None:
        super().__init__(
            "Blank explicit quantifier at:",
            self._with_context_range(expression, range_start, range_end),
        )
class RecExEmptyExplicitQuantifierItemException(RecExExplicitQuantifierException):
    def __init__(self, expression: str, pos: int) -> None:
        super().__init__(
            "Missing item in explicit quantifier at:",
            self._with_context_pointer(expression, pos),
        )
class RecExDoubleExplicitQuantifierRangeOperatorException(RecExExplicitQuantifierException):
    def __init__(self, expression: str, range_start: int, range_end: int) -> None:
        super().__init__(
            "Double range operator in explicit quantifier at:",
            self._with_context_range(expression, range_start, range_end),
        )
class RecExUndefinedExplicitQuantifierRangeException(RecExExplicitQuantifierException):
    def __init__(self, expression: str, pos: int) -> None:
        super().__init__(
            "Undefined range in explicit quantifier at:",
            self._with_context_pointer(expression, pos),
        )
class RecExZeroLengthExplicitQuantifierRangeException(RecExExplicitQuantifierException):
    def __init__(self, expression: str, range_start: int, range_end: int) -> None:
        super().__init__(
            "Zero-length range in explicit quantifier at:",
            self._with_context_range(expression, range_start, range_end),
        )
class RecExDescendingExplicitQuantifierRangeException(RecExExplicitQuantifierException):
    def __init__(self, expression: str, range_start: int, range_end: int) -> None:
        super().__init__(
            "Descending range in explicit quantifier at:",
            self._with_context_range(expression, range_start, range_end),
        )
class RecExOverlappingExplicitQuantifierRangeException(RecExExplicitQuantifierException):
    def __init__(self, expression: str, range_start1: int, range_end1: int, range_start2: int, range_end2: int) -> None:
        super().__init__(
            "Overlapping range in explicit quantifier at:",
            self._with_context_range_range(expression, range_start2, range_end2, range_start1, range_end1),
        )
class RecExExplicitQuantifierIntegerOverflowException(RecExExplicitQuantifierException, ABC):
    def __init__(self, message: str, context: str) -> None:
        super().__init__(message, context)
# region Explicit Quantifier Integer Overflow Exceptions
class RecExExplicitQuantifierCountOverflowException(RecExExplicitQuantifierIntegerOverflowException):
    def __init__(self, expression: str, range_start: int, range_end: int) -> None:
        super().__init__(
            "Explicit quantifier count integer overflow at:",
            self._with_context_range(expression, range_start, range_end),
        )
class RecExExplicitQuantifierRangeStartOverflowException(RecExExplicitQuantifierIntegerOverflowException):
    def __init__(self, expression: str, range_start: int, range_end: int) -> None:
        super().__init__(
            "Explicit quantifier range start integer overflow at:",
            self._with_context_range(expression, range_start, range_end),
        )
class RecExExplicitQuantifierRangeEndOverflowException(RecExExplicitQuantifierIntegerOverflowException):
    def __init__(self, expression: str, range_start: int, range_end: int) -> None:
        super().__init__(
            "Explicit quantifier range end integer overflow at:",
            self._with_context_range(expression, range_start, range_end),
        )
# endregion
# endregion
# endregion
class RecExCharacterClassException(RecExPatternCompilerException, ABC):
    def __init__(self, message: str, context: str) -> None:
        super().__init__(message, context)
# region Character Class Exceptions
class RecExUnopenedClassException(RecExCharacterClassException):
    def __init__(self, expression: str, pos: int) -> None:
        super().__init__(
            "Unopened class at:",
            self._with_context_pointer(expression, pos),
        )
class RecExUnclosedClassException(RecExCharacterClassException):
    def __init__(self, expression: str, range_start: int, range_end: int) -> None:
        super().__init__(
            "Unclosed class at:",
            self._with_context_pointer_range(expression, range_end, range_start, range_end),
        )
class RecExBlankClassException(RecExCharacterClassException):
    def __init__(self, expression: str, range_start: int, range_end: int) -> None:
        super().__init__(
            "Blank class at:",
            self._with_context_range(expression, range_start, range_end),
        )
class RecExCharacterClassRangeException(RecExCharacterClassException, ABC):
    def __init__(self, message: str, context: str) -> None:
        super().__init__(message, context)
# region Character Class Range Exceptions
class RecExUnstartedClassRangeException(RecExCharacterClassRangeException):
    def __init__(self, expression: str, pos: int) -> None:
        super().__init__(
            "Unstarted class range at:",
            self._with_context_pointer(expression, pos),
        )
class RecExUnfinishedClassRangeException(RecExCharacterClassRangeException):
    def __init__(self, expression: str, pos: int) -> None:
        super().__init__(
            "Unfinished class range at:",
            self._with_context_pointer(expression, pos),
        )
class RecExDoubleClassRangeOperatorException(RecExCharacterClassRangeException):
    def __init__(self, expression: str, range_start: int, range_end: int) -> None:
        super().__init__(
            "Double range operator in class at:",
            self._with_context_pointer_range(expression, range_end, range_start, range_end),
        )
class RecExClassInvalidRangeStartException(RecExCharacterClassRangeException):
    def __init__(self, expression: str, range_start: int, range_end: int) -> None:
        super().__init__(
            "Invalid class range start at:",
            self._with_context_pointer(expression, range_start)
            if range_start == range_end
            else self._with_context_range(expression, range_start, range_end + 1),
        )
class RecExClassInvalidRangeFinishException(RecExCharacterClassRangeException):
    def __init__(self, expression: str, range_start: int, range_end: int) -> None:
        super().__init__(
            "Invalid class range end at:",
            self._with_context_pointer(expression, range_start)
            if range_start == range_end
            else self._with_context_range(expression, range_start, range_end + 1),
        )
class RecExZeroLengthClassRangeException(RecExCharacterClassRangeException):
    def __init__(self, expression: str, range_start: int, range_end: int) -> None:
        super().__init__(
            "Zero-length class range at:",
            self._with_context_range(expression, range_start, range_end),
        )
class RecExDescendingClassRangeException(RecExCharacterClassRangeException):
    def __init__(self, expression: str, range_start: int, range_end: int) -> None:
        super().__init__(
            "Descending class range at:",
            self._with_context_range(expression, range_start, range_end),
        )
# endregion
# endregion
# endregion
class RecExReplacementCompilerException(RecExCompilerException, ABC):
    def __init__(self, message: str, context: str) -> None:
        super().__init__(message, context)
# region Replacement Compiler Exceptions
class RecExConditionalNoTargetException(RecExReplacementCompilerException):
    def __init__(self, expression: str, range_start: int, range_end: int) -> None:
        super().__init__(
            "Conditional reference missing preceding group at:",
            self._with_context_range(expression, range_start, range_end),
        )
class RecExConditionalInvalidTargetException(RecExReplacementCompilerException):
    def __init__(self, expression: str, range_start: int, range_end: int) -> None:
        super().__init__(
            "Invalid target for conditional reference at:",
            self._with_context_range(expression, range_start, range_end),
        )
class RecExDoubleConditionalException(RecExReplacementCompilerException):
    def __init__(self, expression: str, range_start: int, range_end: int) -> None:
        super().__init__(
            "Consecutive conditional references without intermediate group at:",
            self._with_context_range(expression, range_start, range_end),
        )
# endregion
class RecExReferenceException(RecExCompilerException, ABC):
    def __init__(self, message: str, context: str) -> None:
        super().__init__(message, context)
# region Reference Exceptions
class RecExIncompleteReferenceException(RecExReferenceException):
    def __init__(self, expression: str, range_start: int, range_end: int) -> None:
        super().__init__(
            "Incomplete reference at:",
            self._with_context_pointer_range(expression, range_end, range_start, range_end),
        )
class RecExUnclosedReferenceNameException(RecExReferenceException):
    def __init__(self, expression: str, range_start: int, range_end: int) -> None:
        super().__init__(
            "Unclosed reference name starting at:",
            self._with_context_pointer_range(expression, range_end, range_start, range_end),
        )
class RecExInvalidCharacterInReferenceNameException(RecExReferenceException):
    def __init__(self, expression: str, range_start: int, range_end: int) -> None:
        super().__init__(
            "Invalid character in reference name at:",
            self._with_context_pointer_range(expression, range_end, range_start, range_end),
        )
class RecExMissingReferenceNameException(RecExReferenceException):
    def __init__(self, expression: str, range_start: int, range_end: int) -> None:
        super().__init__(
            "Missing reference name at:",
            self._with_context_range(expression, range_start, range_end),
        )
class RecExMissingReferenceTerminatorException(RecExReferenceException):
    def __init__(self, expression: str, range_start: int, range_end: int) -> None:
        super().__init__(
            "Missing ';' reference terminator at:",
            self._with_context_pointer_range(expression, range_end, range_start, range_end),
        )
class RecExInvalidReferenceNumberException(RecExReferenceException):
    def __init__(self, expression: str, range_start: int, range_end: int) -> None:
        super().__init__(
            "Invalid character in reference number at:",
            self._with_context_pointer_range(expression, range_end, range_start, range_end),
        )
class RecExMissingReferenceNumberException(RecExReferenceException):
    def __init__(self, expression: str, range_start: int, range_end: int) -> None:
        super().__init__(
            "Missing reference number at:",
            self._with_context_range(expression, range_start, range_end),
        )
class RecExReferenceNumberOverflowException(RecExReferenceException):
    def __init__(self, expression: str, range_start: int, range_end: int) -> None:
        super().__init__(
            "Reference number integer overflow at:",
            self._with_context_range(expression, range_start, range_end),
        )
class RecExUnknownCaptureGroupException(RecExReferenceException):
    def __init__(self, expression: str, range_start: int, range_end: int) -> None:
        super().__init__(
            "Unknown capture group referenced at:",
            self._with_context_range(expression, range_start, range_end),
        )
# endregion
class RecExGroupException(RecExCompilerException, ABC):
    def __init__(self, message: str, context: str) -> None:
        super().__init__(message, context)
# region Group Exceptions
class RecExUnopenedGroupException(RecExGroupException):
    def __init__(self, expression: str, pos: int) -> None:
        super().__init__(
            "Unopened closing parenthesis at:",
            self._with_context_pointer(expression, pos),
        )
class RecExUnclosedGroupException(RecExGroupException):
    def __init__(self, expression: str, start: int, pointer: int) -> None:
        super().__init__(
            "Unclosed opening parenthesis at:",
            self._with_context_pointer_range(expression, pointer, start, pointer),
        )
class RecExMissingGroupSettingTerminatorException(RecExGroupException):
    def __init__(self, expression: str, range_start: int, range_end: int) -> None:
        super().__init__(
            "Missing ':' or ';' group setting terminator at:",
            self._with_context_pointer_range(expression, range_end, range_start, range_end),
        )
class RecExUnclosedGroupNameException(RecExGroupException):
    def __init__(self, expression: str, range_start: int, range_end: int) -> None:
        super().__init__(
            "Unclosed group name starting at:",
            self._with_context_pointer_range(expression, range_end, range_start, range_end),
        )
class RecExInvalidCharacterInGroupNameException(RecExGroupException):
    def __init__(self, expression: str, range_start: int, range_end: int) -> None:
        super().__init__(
            "Invalid character in group name at:",
            self._with_context_pointer_range(expression, range_end, range_start, range_end),
        )
class RecExBlankGroupNameException(RecExGroupException):
    def __init__(self, expression: str, range_start: int, range_end: int) -> None:
        super().__init__(
            "Blank group name at:",
            self._with_context_range(expression, range_start, range_end),
        )
class RecExDuplicateGroupException(RecExGroupException):
    def __init__(self, expression: str, first: tuple[int, int] | None, range_start: int, range_end: int) -> None:
        super().__init__(
            "Duplicate group name defined at:",
            self._with_context_range_range(expression, first[0], first[1], range_start, range_end),
        )
# endregion
class RecExEscapeException(RecExCompilerException, ABC):
    def __init__(self, message: str, context: str) -> None:
        super().__init__(message, context)
# region Escape Exceptions
class RecExIncompleteEscapeSequenceException(RecExEscapeException):
    def __init__(self, expression: str, pos: int) -> None:
        super().__init__(
            "Incomplete escape sequence at:",
            self._with_context_pointer(expression, pos),
        )
class RecExInvalidEscapeSequenceException(RecExEscapeException):
    def __init__(self, expression: str, pos: int) -> None:
        super().__init__(
            "Invalid escape sequence at:",
            self._with_context_pointer(expression, pos),
        )
# endregion
# endregion
class RecExRuntimeException(RecExException, ABC):
    def __init__(self, message: str) -> None:
        super().__init__(message)
# region Runtime Exceptions
class RecExZeroWidthQuantifierLoopException(RecExRuntimeException):
    def __init__(self) -> None:
        super().__init__("Infinite loop prevented: quantifier iteration consumed no input.")
class RecExStepLimitExceededException(RecExRuntimeException):
    def __init__(self) -> None:
        super().__init__("Maximum step limit exceeded.")
class RecExTimeoutExceededException(RecExRuntimeException):
    def __init__(self) -> None:
        super().__init__("Match execution timeout exceeded.")
class RecExRecursionDepthExceededException(RecExRuntimeException):
    def __init__(self) -> None:
        super().__init__("Maximum recursion depth exceeded.")
class RecExUnknownGroupException(RecExRuntimeException):
    def __init__(self, name: Any) -> None:
        formatted: str = f"<{name}>" if isinstance(name, str) else f"{name};"
        super().__init__(f"Unknown capture group referenced: {formatted}")
# endregion
# endregion
# endregion