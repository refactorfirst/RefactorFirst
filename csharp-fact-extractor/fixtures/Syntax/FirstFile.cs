namespace Syntax;

file class Helper
{
    public int One() { return 1; }

    public class Inner
    {
        public int Deep() { return 2; }
    }
}

public class UsesFirst
{
    public int Go() { return new Helper().One(); }

    public int GoDeep() { return new Helper.Inner().Deep(); }
}
