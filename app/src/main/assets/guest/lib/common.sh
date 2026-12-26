# Talks to the app over a Unix socket in its private storage, which other apps cannot reach.
# Request: arguments separated by NUL. Reply: exit code, newline, text.
app_call='
  my $s = IO::Socket::UNIX->new(Peer => "/run/infinna/app.sock") or do { print STDERR "infinna: the app is not answering\n"; exit 69 };
  binmode $s; print $s join("\0", @ARGV); print $s "\0", $in if defined $in; $s->flush; $s->shutdown(1);
  local $/; my ($code, $text) = split /\n/, (<$s> // "70\nno reply\n"), 2;
  if ($code) { print STDERR "infinna: $text" } else { print $text } exit $code;'
app() { perl -MIO::Socket::UNIX -e 'my $in;'"$app_call" -- "$@"; }
app_stdin() { perl -MIO::Socket::UNIX -e 'binmode STDIN; my $in = do { local $/; <STDIN> } // "";'"$app_call" -- "$@"; }

free_mb() { df -Pk / | awk 'NR==2 {print int($4/1024)}'; }
if [ -t 1 ]; then B=$'\e[1m' R=$'\e[31m' G=$'\e[32m' Y=$'\e[33m' D=$'\e[2m' N=$'\e[0m'; else B= R= G= Y= D= N=; fi
