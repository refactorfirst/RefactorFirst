using CSharpFactExtractor;
using Xunit;

public class MultiProjectTests
{
    private static string Fixture => Path.GetFullPath(
        Path.Combine(AppContext.BaseDirectory, "..", "..", "..", "..", "fixtures", "TwoProjects"));

    /// A repository with projects but no solution at its root: every project is analysed, once.
    [Fact]
    public async Task Given_TwoProjectsAndNoSolution_When_BothAreGiven_Then_TypesFromBothAppearOnce()
    {
        var targets = new[]
        {
            Path.Combine(Fixture, "Alpha", "Alpha.csproj"),
            Path.Combine(Fixture, "Beta", "Beta.csproj"),
        };

        Facts facts = await Extractor.RunAsync(targets, Fixture, excludeTests: true);

        Assert.Equal(new[] { "Alpha.AlphaService", "Beta.BaseStore", "Beta.BetaStore", "Beta.Lonely" }, facts.Types.Select(t => t.Fqn));
        Assert.Equal(new[] { "Alpha", "Beta" }, facts.Namespaces);
        TypeFacts alpha = facts.Types.Single(t => t.Name == "AlphaService");
        Assert.Equal("Alpha/AlphaService.cs", alpha.SourceFile);
        Assert.Equal("Beta.BetaStore", Assert.Single(alpha.Dependencies).To);
        // Another type's property is a call to its accessor.
        Assert.Contains("Beta.BetaStore.get_Size()", alpha.Methods.Single(m => m.Name == "Count").CalledForeignMethods);
    }

    /// Alpha references Beta, so loading Alpha alone already brings Beta in; naming Beta too must not double it.
    [Fact]
    public async Task Given_OnlyTheReferencingProject_When_Extracted_Then_TheReferencedProjectIsIncluded()
    {
        Facts facts = await Extractor.RunAsync(new[] { Path.Combine(Fixture, "Alpha", "Alpha.csproj") }, Fixture, excludeTests: true);

        Assert.Equal(new[] { "Alpha.AlphaService", "Beta.BaseStore", "Beta.BetaStore", "Beta.Lonely" }, facts.Types.Select(t => t.Fqn));
    }

    /// Namesakes of a `file` type are looked for inside one project. Each project here has a `file class Lonely`
    /// in namespace Beta and nothing beside it, so neither is tagged with its file, and the one full name is listed once.
    [Fact]
    public async Task Given_AFileLocalTypeAloneInEachOfTwoProjects_When_Extracted_Then_ItKeepsItsPlainNameAndIsListedOnce()
    {
        Facts both = await Extractor.RunAsync(new[] { Path.Combine(Fixture, "Alpha", "Alpha.csproj") }, Fixture, excludeTests: true);
        Facts betaAlone = await Extractor.RunAsync(new[] { Path.Combine(Fixture, "Beta", "Beta.csproj") }, Fixture, excludeTests: true);

        Assert.Equal(new[] { "Beta.Lonely" }, both.Types.Where(t => t.Name == "Lonely").Select(t => t.Fqn));
        Assert.Equal(new[] { "Beta.Lonely" }, betaAlone.Types.Where(t => t.Name == "Lonely").Select(t => t.Fqn));
        // Two declarations, not one: with Alpha loaded, Alpha's is kept (its path comes first); Beta alone has its own.
        Assert.Equal("Alpha/Lonely.cs", both.Types.Single(t => t.Name == "Lonely").SourceFile);
        Assert.Equal("Beta/Lonely.cs", betaAlone.Types.Single(t => t.Name == "Lonely").SourceFile);
    }

    /// Which declaration of a doubled full name is kept does not depend on the order the projects are given in:
    /// projects are read in the order of their paths.
    [Fact]
    public async Task Given_TheSameFullNameInTwoProjects_When_TheProjectsAreGivenInEitherOrder_Then_TheOneFromTheFirstPathIsKept()
    {
        string alpha = Path.Combine(Fixture, "Alpha", "Alpha.csproj");
        string beta = Path.Combine(Fixture, "Beta", "Beta.csproj");

        Facts alphaFirst = await Extractor.RunAsync(new[] { alpha, beta }, Fixture, excludeTests: true);
        Facts betaFirst = await Extractor.RunAsync(new[] { beta, alpha }, Fixture, excludeTests: true);

        Assert.Equal("Alpha/Lonely.cs", alphaFirst.Types.Single(t => t.Name == "Lonely").SourceFile);
        Assert.Equal("Alpha/Lonely.cs", betaFirst.Types.Single(t => t.Name == "Lonely").SourceFile);
    }
}
