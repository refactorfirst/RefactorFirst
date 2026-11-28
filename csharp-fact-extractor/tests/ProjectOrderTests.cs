using CSharpFactExtractor;
using Xunit;

public class ProjectOrderTests
{
    private static readonly string Root = Path.GetFullPath("repo");

    private static string[] Names(params (string Path, string Name)[] projects) =>
        ProjectOrder.InOrder(projects, p => p.Path, p => p.Name, Root).Select(p => p.Name).ToArray();

    /// Windows writes paths with a backslash, which sorts after capitals and digits; a slash sorts before them.
    /// Folders "App" and "AppHost" must come out in the same order whichever way the path is written.
    [Fact]
    public void Given_OneFolderNameStartingAnother_When_PathsUseBackslashes_Then_TheOrderIsTheSameAsWithSlashes()
    {
        var withSlashes = Names(
            (Root + "/AppHost/AppHost.csproj", "AppHost"),
            (Root + "/App/App.csproj", "App"));
        var withBackslashes = Names(
            (Root + Path.DirectorySeparatorChar + @"AppHost\AppHost.csproj", "AppHost"),
            (Root + Path.DirectorySeparatorChar + @"App\App.csproj", "App"));

        Assert.Equal(new[] { "App", "AppHost" }, withSlashes);
        Assert.Equal(new[] { "App", "AppHost" }, withBackslashes);
    }

    /// A project built for several frameworks is loaded once per framework, each time with the same path.
    [Fact]
    public void Given_OneProjectFileLoadedPerFramework_When_Ordered_Then_TheProjectNameSettlesTheOrder()
    {
        string path = Path.Combine(Root, "Lib", "Lib.csproj");

        Assert.Equal(new[] { "Lib(net10.0)", "Lib(net8.0)" }, Names((path, "Lib(net8.0)"), (path, "Lib(net10.0)")));
        Assert.Equal(new[] { "Lib(net10.0)", "Lib(net8.0)" }, Names((path, "Lib(net10.0)"), (path, "Lib(net8.0)")));
    }

    /// A project the workspace gives no file path for is still ordered.
    [Fact]
    public void Given_AProjectWithNoPath_When_Ordered_Then_ItIsReadFirstAndNothingFails()
    {
        string?[] paths = { Path.Combine(Root, "App", "App.csproj"), null };

        var ordered = ProjectOrder.InOrder(paths, p => p, p => p ?? "none", Root).ToArray();

        Assert.Equal(new[] { null, paths[0] }, ordered);
    }
}
