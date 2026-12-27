using System;
using System.IO;

// Compiled as ITHelpDesk.exe into a disposable test folder, never shipped.
internal static class PreserveDatabaseTest
{
    private static void ExpectBlocked(Action operation)
    {
        try { operation(); }
        catch (IOException) { return; }
        throw new Exception("Expected migration to be blocked.");
    }

    public static int Main(string[] args)
    {
        string root = Path.GetFullPath(args[0]);
        if (args[1] == "installed")
        {
            ExpectBlocked(() => PreserveDatabase.RequireClosedInstallation(root));
            Console.WriteLine("Running installed copy blocked.");
            return 0;
        }
        PreserveDatabase.RequireClosedInstallation(root);
        PreserveDatabase.CopyLegacy(root);
        string legacy = Path.Combine(root, "ITHelpDesk", "helpdesk.db");
        string target = Path.Combine(root, "ITHelpDeskData", "helpdesk.db");
        File.WriteAllText(legacy, "migration fixture");
        using (File.Open(legacy, FileMode.Open, FileAccess.ReadWrite, FileShare.None))
            ExpectBlocked(() => PreserveDatabase.CopyLegacy(root));
        File.WriteAllText(legacy + "-wal", "fixture");
        ExpectBlocked(() => PreserveDatabase.CopyLegacy(root));
        File.Delete(legacy + "-wal");
        PreserveDatabase.CopyLegacy(root);
        PreserveDatabase.CopyLegacy(root);
        File.AppendAllText(legacy, "conflict");
        ExpectBlocked(() => PreserveDatabase.CopyLegacy(root));
        if (File.ReadAllText(target) != "migration fixture")
            throw new Exception("Migration changed the destination.");
        Console.WriteLine("Portable copy allowed. Locks, sidecars and conflicts blocked.");
        return 0;
    }
}
