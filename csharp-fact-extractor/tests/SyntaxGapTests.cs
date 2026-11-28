using CSharpFactExtractor;
using Xunit;

/// Newer or less common C# syntax that the extractor used to read wrongly.
public class SyntaxGapTests
{
    private static string Fixture => Path.GetFullPath(
        Path.Combine(AppContext.BaseDirectory, "..", "..", "..", "..", "fixtures", "Syntax"));

    private static readonly Lazy<Task<Facts>> Extracted = new(() =>
        Extractor.RunAsync(new[] { Path.Combine(Fixture, "Syntax.csproj") }, Fixture, excludeTests: true));

    private static async Task<TypeFacts> TypeNamed(string name) => (await Extracted.Value).Types.Single(t => t.Name == name);

    private static async Task<MethodFacts> Method(string type, string method) =>
        (await TypeNamed(type)).Methods.Single(m => m.Name == method);

    /// The compiler gives every record an EqualityContract property; nobody wrote it, so it is not a method of the record.
    [Fact]
    public async Task Given_ARecord_When_Extracted_Then_OnlyTheMembersItDeclaresAreMethods()
    {
        TypeFacts point = await TypeNamed("Point");

        Assert.Equal(
            new[] { "Point(int,int)", "get_X()", "get_Y()", "set_X(int)", "set_Y(int)" },
            point.Methods.Select(m => m.Signature).OrderBy(s => s, StringComparer.Ordinal));
        Assert.Equal(0, point.ProtectedMembers);
    }

    /// An assignment can reach a property through a tuple, parentheses or `?.`; it is still a write.
    [Theory]
    [InlineData("Tuple", new[] { "Syntax.Order.set_Total(int)" })]
    [InlineData("TupleWithLocal", new[] { "Syntax.Order.set_Total(int)" })]
    [InlineData("Parenthesized", new[] { "Syntax.Order.set_Total(int)" })]
    [InlineData("NullConditional", new[] { "Syntax.Order.set_Total(int)" })]
    [InlineData("NestedTuple", new[] { "Syntax.Order.set_Total(int)" })]
    [InlineData("NullConditionalBump", new[] { "Syntax.Order.get_Total()", "Syntax.Order.set_Total(int)" })]
    [InlineData("NullConditionalRead", new[] { "Syntax.Order.get_Total()" })]
    public async Task Given_APropertyOfAnotherType_When_ReachedThroughATupleParenthesesOrNullConditional_Then_TheMatchingAccessorIsCalled(string method, string[] expected)
    {
        Assert.Equal(expected, (await Method("Writer", method)).CalledForeignMethods);
    }

    /// `nameof(a.Total)` is the text "Total"; nothing is read when the program runs.
    [Fact]
    public async Task Given_APropertyInsideNameof_When_Extracted_Then_NoAccessorIsCalled()
    {
        Assert.Empty((await Method("Writer", "NameOf")).CalledForeignMethods);
    }

    /// An indexer is a property without a name: `grid[0] = 1` calls its setter, `grid[0]` its getter.
    [Theory]
    [InlineData("Write", new[] { "Syntax.Grid.set_Item(int,int)" })]
    [InlineData("Read", new[] { "Syntax.Grid.get_Item(int)" })]
    [InlineData("Bump", new[] { "Syntax.Grid.get_Item(int)", "Syntax.Grid.set_Item(int,int)" })]
    [InlineData("ReadIfAny", new[] { "Syntax.Grid.get_Item(int)" })]
    [InlineData("Create", new[] { "Syntax.Grid.set_Item(int,int)" })]
    public async Task Given_AnIndexerOfAnotherType_When_ReadOrWritten_Then_TheMatchingAccessorIsCalled(string method, string[] expected)
    {
        Assert.Equal(expected, (await Method("GridUser", method)).CalledForeignMethods);
    }

    /// `field` inside an accessor is the attribute behind the property.
    [Theory]
    [InlineData("get_Value")]
    [InlineData("set_Value")]
    public async Task Given_AnAccessorThatUsesTheFieldKeyword_When_Extracted_Then_ItUsesItsOwnAttribute(string accessor)
    {
        TypeFacts clamped = await TypeNamed("Clamped");

        Assert.Equal(new[] { "Value" }, clamped.Attributes.Select(a => a.Name));
        Assert.Equal(new[] { "Value" }, clamped.Methods.Single(m => m.Name == accessor).AccessedOwnAttributes);
    }

    /// Two `file class Helper` in two files are two types; each caller must point at its own.
    [Fact]
    public async Task Given_TwoFileLocalTypesWithOneName_When_Extracted_Then_BothAreKeptAndToldApartByFile()
    {
        Facts facts = await Extracted.Value;

        Assert.Equal(
            new[] { "Syntax.Helper@FirstFile", "Syntax.Helper@SecondFile" },
            facts.Types.Where(t => t.Name == "Helper").Select(t => t.Fqn));
        Assert.Equal(new[] { "Syntax.Helper@FirstFile.One()" }, (await Method("UsesFirst", "Go")).CalledForeignMethods);
        Assert.Equal(new[] { "Syntax.Helper@SecondFile.Two()" }, (await Method("UsesSecond", "Go")).CalledForeignMethods);
    }

    /// Files that share a name are told apart by their folder, and a dot in a file name does not end up in the type's name.
    [Fact]
    public async Task Given_FileLocalTypesInFilesWithOneName_When_Extracted_Then_TheFolderTellsThemApart()
    {
        Facts facts = await Extracted.Value;

        Assert.Equal(
            new[] { "Syntax.Tool@A_Helpers", "Syntax.Tool@B_Helpers", "Syntax.Tool@Dotted_Part", "Syntax.Tool@Dotted_Part~2", "Syntax.Tool@Dotted_Part~3" },
            facts.Types.Where(t => t.Name == "Tool").Select(t => t.Fqn));
        Assert.Equal(new[] { "Syntax.Tool@A_Helpers.RunA()" }, (await Method("UsesA", "Go")).CalledForeignMethods);
        Assert.Equal(new[] { "Syntax.Tool@B_Helpers.RunB()" }, (await Method("UsesB", "Go")).CalledForeignMethods);
    }

    /// A file name can hold characters that mean something in a type's name: `$` joins nested types, and a space or
    /// a bracket has no place in one. Each becomes `_`, and two files that then read the same are numbered as usual.
    [Fact]
    public async Task Given_FileLocalTypesInFilesWithOddCharacters_When_Extracted_Then_TheTagHoldsOnlyLettersDigitsAndUnderscores()
    {
        Facts facts = await Extracted.Value;

        Assert.Equal(
            new[] { "Syntax.Gadget@Odd_Name", "Syntax.Gadget@Odd_Name~2", "Syntax.Gadget@Odd__copy_" },
            facts.Types.Where(t => t.Name == "Gadget").Select(t => t.Fqn).OrderBy(f => f, StringComparer.Ordinal));
        // `Odd$Name.cs` comes first in path order, so it keeps the plain tag and `Odd_Name.cs` is numbered.
        Assert.Equal(new[] { "Syntax.Gadget@Odd_Name.RunDollar()" }, (await Method("UsesDollar", "Go")).CalledForeignMethods);
        Assert.Equal(new[] { "Syntax.Gadget@Odd_Name~2.RunPlain()" }, (await Method("UsesOddPlain", "Go")).CalledForeignMethods);
        Assert.Equal(new[] { "Syntax.Gadget@Odd__copy_.RunCopy()" }, (await Method("UsesCopy", "Go")).CalledForeignMethods);
    }

    /// `Dotted.Part.cs` and `Dotted_Part.cs` read the same once the dot is replaced; the second one in path order is numbered.
    /// The number skips any name a real file already has: `Dotted_Part~2.cs` keeps "Dotted_Part~2", so the numbered one is "~3".
    [Fact]
    public async Task Given_FileLocalTypesInFilesThatDifferOnlyByDotAndUnderscore_When_Extracted_Then_BothAreKept()
    {
        Assert.Equal(new[] { "Syntax.Tool@Dotted_Part~3.RunUnderscore()" }, (await Method("UsesUnderscore", "Go")).CalledForeignMethods);
        Assert.Contains("Syntax.Tool@Dotted_Part.RunDotted()", (await Method("UsesDotted", "Go")).CalledForeignMethods);
    }

    /// A file whose own name looks like a numbered one must not end up sharing a name with the numbered one.
    [Fact]
    public async Task Given_AFileNamedLikeANumberedTag_When_Extracted_Then_ItsTypeKeepsItsOwnName()
    {
        Assert.Equal(new[] { "Syntax.Tool@Dotted_Part~2.RunTilde()" }, (await Method("UsesTilde", "Go")).CalledForeignMethods);
        Facts facts = await Extracted.Value;
        Assert.Equal(new[] { "RunTilde" }, facts.Types.Single(t => t.Fqn == "Syntax.Tool@Dotted_Part~2").Methods.Select(m => m.Name));
        Assert.Equal(new[] { "RunUnderscore" }, facts.Types.Single(t => t.Fqn == "Syntax.Tool@Dotted_Part~3").Methods.Select(m => m.Name));
    }

    /// `file class Gen` and `file class Gen<T>` in one file are two types.
    [Fact]
    public async Task Given_AFileLocalTypeAndItsGenericNamesake_When_Extracted_Then_BothAreKept()
    {
        Facts facts = await Extracted.Value;

        Assert.Equal(
            new[] { "Syntax.Gen@Dotted_Part", "Syntax.Gen`1@Dotted_Part" },
            facts.Types.Where(t => t.Name == "Gen").Select(t => t.Fqn));
        Assert.Equal(
            new[] { "Syntax.Gen@Dotted_Part.Plain()", "Syntax.Gen`1@Dotted_Part.Generic()", "Syntax.Tool@Dotted_Part.RunDotted()" },
            (await Method("UsesDotted", "Go")).CalledForeignMethods);
    }

    /// An `extension(...) { }` block is not a type of its own; its members belong to the static class around it.
    /// A member is named with its receiver, as a classic `this` extension method is, so two blocks can each have a `Twice`.
    [Fact]
    public async Task Given_ExtensionBlocks_When_Extracted_Then_TheirMembersBelongToTheEnclosingClassWithTheReceiverInTheSignature()
    {
        Facts facts = await Extracted.Value;

        Assert.DoesNotContain(facts.Types, t => t.Name.Length == 0 || t.Fqn.EndsWith('$'));
        TypeFacts ext = await TypeNamed("Ext");
        Assert.Equal(
            new[] { "Size<T>(List<T>)", "Twice(Grid)", "Twice(Order)", "Zero()", "get_Doubled(Order)" },
            ext.Methods.Select(m => m.Signature).OrderBy(s => s, StringComparer.Ordinal));
        Assert.Equal(new[] { "Syntax.Grid", "Syntax.Order" }, ext.Dependencies.Select(d => d.To));
        Assert.Equal(1, ext.Methods.Single(m => m.Signature == "Twice(Order)").Parameters);
        // A static member of the block has no receiver: it compiles to a static method without one.
        Assert.Equal(0, ext.Methods.Single(m => m.Signature == "Zero()").Parameters);
    }

    /// However an extension member is called, the call names it the way it names itself.
    [Theory]
    [InlineData("Go", "Syntax.Ext.Twice(Order)")]
    [InlineData("GoStatic", "Syntax.Ext.Twice(Order)")]
    [InlineData("GoGrid", "Syntax.Ext.Twice(Grid)")]
    [InlineData("GoProperty", "Syntax.Ext.get_Doubled(Order)")]
    [InlineData("GoGeneric", "Syntax.Ext.Size<T>(List<T>)")]
    [InlineData("GoStaticMember", "Syntax.Ext.Zero()")]
    public async Task Given_AnExtensionBlockMember_When_Called_Then_TheCallUsesTheSameSignature(string method, string expected)
    {
        Assert.Equal(new[] { expected }, (await Method("ExtUser", method)).CalledForeignMethods);
    }

    /// An indexer of a library type is a call, as a library property is. An array element is not: an array has no indexer.
    [Theory]
    [InlineData("ListRead", new[] { "System.Collections.Generic.List.get_Item(int)" })]
    [InlineData("ListWrite", new[] { "System.Collections.Generic.List.set_Item(int,T)" })]
    [InlineData("TextRead", new[] { "System.String.get_Chars(int)" })]
    [InlineData("MapRead", new[] { "System.Collections.Generic.Dictionary.get_Item(TKey)" })]
    [InlineData("MapCreate", new[] { "System.Collections.Generic.Dictionary.set_Item(TKey,TValue)" })]
    [InlineData("ArrayRead", new string[0])]
    [InlineData("ArrayWrite", new string[0])]
    public async Task Given_AnIndexerOfALibraryType_When_ReadOrWritten_Then_ItIsACallAndAnArrayElementIsNot(string method, string[] expected)
    {
        Assert.Equal(expected, (await Method("LibraryUser", method)).CalledForeignMethods);
    }

    /// The file is added to a `file` type's name only to tell it from a namesake. Alone, it keeps its plain name.
    [Fact]
    public async Task Given_AFileLocalTypeWithNoNamesake_When_Extracted_Then_ItKeepsItsPlainName()
    {
        Assert.Equal("Syntax.Solo", (await TypeNamed("Solo")).Fqn);
        Assert.Equal(new[] { "Syntax.Solo.Run()" }, (await Method("UsesSolo", "Go")).CalledForeignMethods);
    }

    /// A public class and a `file` class of one name: the public one keeps its plain name, the `file` one is tagged,
    /// and inside the `file` class's own file the name means the `file` class.
    [Fact]
    public async Task Given_APublicTypeAndAFileLocalTypeWithOneName_When_Extracted_Then_OnlyTheFileLocalOneIsTagged()
    {
        Facts facts = await Extracted.Value;

        Assert.Equal(
            new[] { "Syntax.Mixed", "Syntax.Mixed@MixedFile" },
            facts.Types.Where(t => t.Name == "Mixed").Select(t => t.Fqn).OrderBy(f => f, StringComparer.Ordinal));
        Assert.Equal(new[] { "Syntax.Mixed.Open()" }, (await Method("UsesOpenMixed", "Go")).CalledForeignMethods);
        Assert.Equal(new[] { "Syntax.Mixed@MixedFile.Hidden()" }, (await Method("UsesHiddenMixed", "Go")).CalledForeignMethods);
    }

    /// More ways to reach an indexer or a property in an assignment: `?[ ]`, a tuple, a longer `?.` chain, `( )++`.
    [Theory]
    [InlineData("IndexWriteIfAny", new[] { "Syntax.Grid.set_Item(int,int)" })]
    [InlineData("IndexInTuple", new[] { "Syntax.Grid.set_Item(int,int)" })]
    [InlineData("DeepNullConditional", new[] { "Syntax.Line.get_Inner()", "Syntax.Order.set_Total(int)" })]
    [InlineData("ParenthesizedBump", new[] { "Syntax.Order.get_Total()", "Syntax.Order.set_Total(int)" })]
    public async Task Given_AnIndexerOrPropertyOfAnotherType_When_AssignedThroughALessCommonForm_Then_TheMatchingAccessorIsCalled(string method, string[] expected)
    {
        Assert.Equal(expected, (await Method("FormsUser", method)).CalledForeignMethods.OrderBy(c => c, StringComparer.Ordinal));
    }

    /// `nameof` is only special when nothing else is called that: a type's own `nameof` method is an ordinary call,
    /// and what is passed to it is read.
    [Fact]
    public async Task Given_ATypeWithItsOwnMethodCalledNameof_When_ItIsCalled_Then_TheArgumentIsRead()
    {
        Assert.Equal(new[] { "Syntax.Order.get_Total()" }, (await Method("Shadow", "Go")).CalledForeignMethods);
    }

    /// Nothing inside `nameof(...)` is a call, but the type named there is still a dependency.
    [Fact]
    public async Task Given_ATypeNamedOnlyInsideNameof_When_Extracted_Then_ItIsStillADependency()
    {
        Assert.Equal(new[] { "Syntax.Grid" }, (await TypeNamed("NameofOnly")).Dependencies.Select(d => d.To));
        Assert.Empty((await Method("NameofOnly", "Go")).CalledForeignMethods);
    }

    /// A type nested in a tagged `file` type carries the tag of the type around it, so the tag sits before the "$".
    [Fact]
    public async Task Given_ATypeNestedInATaggedFileLocalType_When_Extracted_Then_ItsNameCarriesTheTag()
    {
        Assert.Equal("Syntax.Helper@FirstFile$Inner", (await TypeNamed("Inner")).Fqn);
        Assert.Equal(new[] { "Syntax.Helper@FirstFile$Inner.Deep()" }, (await Method("UsesFirst", "GoDeep")).CalledForeignMethods);
    }

    /// An indexer inherited from a base class is listed as `this[]`, the name the compiler gives it.
    [Fact]
    public async Task Given_ASubclassThatUsesItsBaseClassIndexer_When_Extracted_Then_ItIsListedAsThisBrackets()
    {
        Assert.Equal(new[] { "this[]" }, (await TypeNamed("TallGrid")).UsedParentMembers);
    }

    /// A record struct is read as a record class is: the members written for it, nothing the compiler adds.
    [Fact]
    public async Task Given_ARecordStruct_When_Extracted_Then_OnlyTheMembersItDeclaresAreMethods()
    {
        TypeFacts extent = await TypeNamed("Extent");

        Assert.Equal(
            new[] { "Extent(int,int)", "get_High()", "get_Wide()", "set_High(int)", "set_Wide(int)" },
            extent.Methods.Select(m => m.Signature).OrderBy(s => s, StringComparer.Ordinal));
        Assert.Equal(0, extent.ProtectedMembers);
    }
}
