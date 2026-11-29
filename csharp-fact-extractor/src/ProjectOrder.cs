namespace CSharpFactExtractor;

/// Decides the order projects are read in, so that which declaration of a doubled full name is kept
/// is the same on every machine and for every way the projects were loaded.
public static class ProjectOrder
{
    /// By the project file's path under the root, written with "/" whatever the system uses, then by the
    /// project's name: a project built for several frameworks is loaded once per framework with one path.
    public static IEnumerable<T> InOrder<T>(IEnumerable<T> projects, Func<T, string?> filePath, Func<T, string> name, string root) =>
        projects
            .OrderBy(p => PathUnderRoot(filePath(p), root), StringComparer.Ordinal)
            .ThenBy(name, StringComparer.Ordinal);

    private static string PathUnderRoot(string? filePath, string root) =>
        filePath is null ? "" : Path.GetRelativePath(root, filePath).Replace('\\', '/');
}
