id=git name=Git bin=/usr/bin/git size=126 source=Debian apt='git ca-certificates' about='Version control' docs=https://git-scm.com/doc

# ca-certificates stays: other tools need it for secure connections.
tool_remove() { apt_remove git; }
