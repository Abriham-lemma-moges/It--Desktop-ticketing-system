// Embedded in the MSI. Runs as the installing user before RemoveExistingProducts.
using System;
using System.IO;
using System.Security.Cryptography;
using System.Diagnostics;

public static class PreserveDatabase
{
    private static string Digest(Stream input)
    {
        input.Position = 0;
        using (var hash = SHA256.Create())
            return Convert.ToBase64String(hash.ComputeHash(input));
    }

    private static void RequireClosedDatabase(string path)
    {
        foreach (var suffix in new [] { "-wal", "-shm", "-journal" })
            if (File.Exists(path + suffix))
                throw new IOException("SQLite sidecar present. Close the application and recover the database before retrying.");
    }

    // Portable copies can have the same process name. Only the installed
    // launcher being replaced can lock the installation directory.
    internal static void RequireClosedInstallation(string local)
    {
        string launcher = Path.GetFullPath(Path.Combine(local, "ITHelpDesk", "ITHelpDesk.exe"));
        if (!File.Exists(launcher)) return;
        foreach (Process process in Process.GetProcessesByName("ITHelpDesk"))
        {
            using (process)
            {
                try
                {
                    if (String.Equals(process.MainModule.FileName, launcher, StringComparison.OrdinalIgnoreCase))
                        throw new IOException("Close the installed IT Help Desk application before upgrading. PID " + process.Id);
                }
                catch (InvalidOperationException)
                {
                    if (!process.HasExited) throw;
                }
                catch (System.ComponentModel.Win32Exception)
                {
                    if (!process.HasExited) throw;
                }
            }
        }
    }

    public static void CopyLegacy(string local)
    {
        if (String.IsNullOrWhiteSpace(local) || !Path.IsPathRooted(local))
            throw new IOException("Cannot resolve the user's local data folder.");
        var oldFile = Path.Combine(local, "ITHelpDesk", "helpdesk.db");
        var data = Path.Combine(local, "ITHelpDeskData");
        var target = Path.Combine(data, "helpdesk.db");
        RequireClosedDatabase(oldFile);
        try { File.GetAttributes(oldFile); }
        catch (FileNotFoundException) { return; }
        catch (DirectoryNotFoundException) { return; }

        using (var original = File.Open(oldFile, FileMode.Open, FileAccess.Read, FileShare.None))
        {
            RequireClosedDatabase(oldFile);
            if (original.Length == 0) throw new IOException("Empty legacy database.");
            var expected = Digest(original);
            Directory.CreateDirectory(data);
            RequireClosedDatabase(target);
            if (File.Exists(target))
            {
                using (var existing = File.Open(target, FileMode.Open, FileAccess.Read, FileShare.None))
                    if (Digest(existing) != expected)
                        throw new IOException("Conflicting databases. Neither copy has been overwritten.");
                return;
            }
            var temp = Path.Combine(data, Guid.NewGuid().ToString("N") + ".tmp");
            try
            {
                using (var output = new FileStream(temp, FileMode.CreateNew, FileAccess.Write, FileShare.None))
                {
                    original.Position = 0;
                    original.CopyTo(output);
                    output.Flush(true);
                }
                using (var copy = File.OpenRead(temp))
                    if (Digest(copy) != expected) throw new IOException("Database copy checksum mismatch.");
                File.Move(temp, target);
            }
            finally { if (File.Exists(temp)) File.Delete(temp); }
        }
    }

    public static int Main(string[] args)
    {
        try
        {
            if (args.Length != 1 || args[0] != "migrate")
                throw new ArgumentException("Expected the migrate command.");
            string local = Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData);
            RequireClosedInstallation(local);
            CopyLegacy(local);
            return 0;
        }
        catch (Exception error)
        {
            try { File.WriteAllText(Path.Combine(Path.GetTempPath(), "ITHelpDesk-migration.log"), error.ToString()); }
            catch { }
            return 1;
        }
    }
}
