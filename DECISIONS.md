# Decision log

The decisions the code of this repository points at. Each number is handed out once. It is never
used again and never changed, so a citation always finds its entry. A decision which is overturned
keeps its entry. The entry is marked as superseded and names the entry which replaced it.

A citation in code reads `see decision 2 in the repository's DECISIONS.md`. It names an entry of
THIS repository only. A decision which the platform shares has its own entry in
`adapter-platform-integration`, written from the platform's side. A pointer into another repository
breaks easily, and this log exists to avoid exactly that.

The links below point into this repository's [`README.md`](./README.md). It has the details an entry
leaves out on purpose.

### 1. The nodes of the application are the cluster

The hints live in Hazelcast members inside the application's own nodes. They do not live in a
Hazelcast cluster which somebody operates next to the application. This cache exists for one reason.
A team which goes from one node to two should not have to run a component it did not have before. A
client of a separate cluster would give that team exactly the operations work which the in-memory
default was meant to save them.

The price is that forming the cluster becomes part of the deployment, and that price is real. A
member which finds nobody forms a cluster of one, and nothing looks wrong. Every node has its private
cache again. The application behaves exactly as before, and the problem which brought the team here
is still there. That is why the size of the cluster is stated at startup. Every change of members is
logged with the new size, at DEBUG. And a member which is alone repeats that warning for as long as it is
alone. So discovery, the way nodes find each other, is part of this repository's design and not
just a sentence in its README. It supports all four ways a deployment can offer for this: multicast, a list of
a few members, a headless Kubernetes service resolved through DNS, and the endpoints of a Kubernetes
service read through its API.

A client of a separate cluster stays possible for installations which already run Hazelcast. It
would be a module of its own, never a switch inside this one. The two fail in different ways, need
different things operated and need different documentation. What this repository does support is
using an instance the application already provides. That is the same JVM, so it is still no new
component.

### 2. Every method answers as if the cache were empty rather than throwing

An entry of this cache is a hint. The platform asks the adapter which a hint names. Where the hint
was wrong, the platform repairs the entry. So a wrong or missing hint costs one probing walk and
never gives a wrong result. That is why the hints can live in infrastructure which may be away. It
only holds as long as this implementation never turns a missing hint into an exception.

So every method catches what the Hazelcast API can throw and answers like an empty cache. `get`
returns nothing. `put`, `putEnded` and `invalidate` return quietly. A member which cannot start at
all is handled the same way, one level higher. The application boots with the in-memory cache of
the platform, one per node, and a warning says what is degraded. Nothing here ever ends a boot
because Hazelcast is away. Nothing makes an operation fail which would have worked without a cache.

This will look wrong to somebody later. It hides an infrastructure failure from the application's
operations, and it does so on purpose. The failure shows up in the log. The message says two things:
what is degraded, and that workflow operations are not affected. It is reported once per interval,
not once per call. A cluster whose Hazelcast is gone fails on every call, and a line per call would
bury the real problem under its symptoms.

### 3. A snapshot reaches Maven Central again, without a sources jar, and a refused request is repeated

Proposed by stories 2162 and 2160, 2026-11-13. Story 2158 brought the profile `publish-snapshots`,
which sends a snapshot to GitHub Packages and to the snapshot repository of Maven Central in one
build. It wrote no decision here. `adapter-platform-integration` made the same change, see decision
139 in adapter-platform-integration for the URL and decision 140 in adapter-platform-integration for
the sources jar and the repeats.

**The snapshot reaches Maven Central again.** The profile `publish-snapshots` sets the snapshot
repository of the POM to GitHub Packages, because that is where `maven-deploy-plugin` uploads.
`central-publishing-maven-plugin` 0.12.0 reads the same setting: where its configuration names no
`centralSnapshotsUrl`, it uploads a snapshot to the snapshot repository of the POM. So since story
2158 every snapshot of this repository went to GitHub Packages twice and never to Maven Central, and
the build stayed green. The configuration of the plugin in the profile now names
`https://central.sonatype.com/repository/maven-snapshots/` as `centralSnapshotsUrl`. The modules
which are not published keep `skip.central.release`, so the list of published modules is the same as
before.

**A snapshot carries no sources jar.** Maven Central answers the GitHub runners with 429 Too Many
Requests, and every file a publish uploads is one more request. The root POM no longer binds
`maven-source-plugin`, so a snapshot carries the jar, the POM and their checksums, and nothing else.
GitHub Packages gets no sources jar either, because both repositories get their files from one
build. A release still carries a sources jar and a javadoc jar: the release workflow runs with the
profile `release` of `io.vanillabp:release-parent`, which binds both. A developer who opens a class
of a snapshot in the IDE sees decompiled code again, as before the root POM bound the plugin.
Modules which build no jar and publish nothing (`test-coverage-report/coverage-gate`) bind the
plugin themselves. Without a file of its own in a module, `central-publishing-maven-plugin` stops
the whole publish, also for a module it leaves out, and the sources jar is the one file such a
module has.

**A refused request is repeated.** `.mvn/maven.config` tells Maven to repeat a request which a
server answers with 429 or 503. It repeats a request at most twice and waits as long as the
`Retry-After` header asks, up to 35 minutes. Central blocks a runner for about half an hour, and
every request during the block makes it longer, so waiting once is better than asking again. Maven
also uploads one file after the other instead of five at once. The file applies to every build of
this repository, on a laptop and in a pull request as well.

**Where it is referred to:** the comments at `centralSnapshotsUrl` and `skipPublishing` in the
profile `publish-snapshots` of `pom.xml`, the comment in `pom.xml` where `maven-source-plugin` used
to be bound, the comment at `maven-source-plugin` in the POM of each module which builds no jar, and
the comments in `.mvn/maven.config`. None of them cites a number.

### 4. A version which a platform BOM manages gets no pin here, and each platform module takes its own BOM

Spring Boot and Quarkus each publish a BOM (bill of materials) with the versions of the libraries
they bring. That BOM answers a question nobody here should have to ask: does this version of a
library fit the Spring Boot or Quarkus version in use? The platform has already answered it.

**What a platform manages gets no version of ours.** A library which the Spring Boot BOM or the
Quarkus BOM manages, or which a Spring Boot starter or a Quarkus extension brings along, gets no
version property and no pin in this repository. Renovate raises the BOM, and the library moves with
it.

**Each platform has its own versions.** A Spring Boot module imports the Spring Boot BOM. A Quarkus
module imports the Quarkus BOM. No module imports both. Where both are imported, the first import
wins for every library the two have in common, and the other platform gets a version it was not
built for. This happened with H2: the Spring Boot BOM was imported first, so the Quarkus half got H2
2.4, but Quarkus 3.40.2 needs 2.5.

**A pin of our own is an exception, and its comment says why and when it goes.** There are three
reasons for such a pin. Neither BOM manages the library. A security fix is needed before the BOM has
it. Or a BOM brings a broken version. The comment stands right at the pin. It gives the reason and
says what has to happen before the pin can go, for example "until Spring Boot manages Nimbus" or
"until the Quarkus BOM has 2.5.252 or later". Whoever takes a framework update (Spring Boot,
Quarkus, the BOM of the BPMS) reads these comments, and removes in that same update every pin whose
condition is now met.

**When the two platforms want different versions.** Quarkus may already want a newer version of a
library while Spring Boot still wants the older one, or the other way round. An application runs on
one platform only, so at run time the BOM of its platform wins. The platform modules build and test
with the version of their own platform. A shared module holds code which both halves use (`core`
here). It sets no version of its own, compiles against the older of the two versions, and uses only
API which both versions have. The tests of each platform module prove that the shared code works
with the version of that platform. If the two APIs drift apart, the part which differs moves out of
the shared module into the two platform modules.

**A pin without such a comment is not one of the platform's.** It names a library which neither
BOM brings. It is still checked at every framework update, because a BOM may have taken the
library on since.

POMs written before this entry may still pin what a BOM manages. They are cleaned up in a change of
their own. A new pin follows this entry from now on.

**Addendum:** The modules which both platforms use now get their versions from a parent POM of
their own. `core` and the coverage gate inherit `shared-parent/pom.xml`. That POM holds the versions
of the libraries they use: SLF4J, JUnit, Mockito, AssertJ and Logback. So "sets no version of its
own" now means that the POM of the shared module sets none. The versions in `shared-parent/pom.xml`
are pins of ours, although a BOM manages each of these libraries. A shared module cannot import a
BOM, because either BOM would give it the version of one platform only. Each pin is the older of the
two versions which the two BOMs manage. Where only one BOM manages the library, it is that BOM's
version. These versions do not move with Renovate. Renovate leaves the file alone, because it would
raise a version past the older BOM. Instead, `SharedVersionsTest` in the coverage gate fails when a
version there is newer than a BOM which manages it, or when both BOMs manage it and it is not the
older one. Whoever takes a framework update raises a version there when the older BOM raises it.
The rule "neither BOM manages the library" is now read per module: a platform module pins a library
which its own BOM does not manage, even where the other BOM does. For that reason `quarkus/pom.xml`
pins AssertJ, SLF4J and ShrinkWrap. The root POM imports neither BOM any more, and it pins no
library which a BOM manages, except Hazelcast. This was the clean-up of the older POMs which the
paragraph above announced.

### 5. An interval takes an ISO-8601 duration only, on both platforms

Proposed on 2026-12-07, for the next patch release. The platform made the same change for its own
keys, see decision 156 in adapter-platform-integration.

**What was wrong.** `alone-reminder-interval` and `failure-log-interval` were bound as
`java.time.Duration`, and each platform converted them in its own way. Spring Boot reads a number
without a unit as milliseconds, and Quarkus reads it as seconds. Each of them also has a short form
of its own, such as `30s`. So `alone-reminder-interval: 300` meant five minutes on Quarkus and 300
milliseconds on Spring Boot, and neither said so. The message for a wrong interval even offered
`30s` as an example.

**What.** Both keys accept an ISO-8601 duration only, such as `PT30S` or `PT5M`. The defaults stay
`PT5M` and `PT1M`. The core model keeps the values as text, as they were written. Spring Boot binds
that text, and the Quarkus mapping binds it as a `String`, so neither platform converts anything.
`HazelcastElectionCacheProperties.validate()` checks both keys first, with `IsoDuration` of the
platform, and ends the start with one message for both. The message uses the platform's words. It
shows the ISO form of what was probably meant, so the fix is a copy and paste. A number gets both
readings, in milliseconds and in seconds, because only the old platform knew which one was meant.
Zero, a negative value and anything shorter than a millisecond are refused as well, because a member
cannot repeat a warning at such an interval.

On Quarkus, the cache bean is built only when the BPMS election first asks for it. So the producer
also checks the configuration when the application starts, and a wrong value ends the start on
both platforms. Before, Quarkus found it at the first election.

This only changes which values the keys accept. An application which wrote another form gets a
message at its next start which says what to write. That is why a patch release may do it.

**What it costs.** The getters of the two intervals return the text now, and two new methods,
`aloneReminderInterval()` and `failureLogInterval()`, return the duration. The core module depends
on the platform's `migration-adapter` for `IsoDuration`. Both platform integrations bring that
module anyway. The keys of this cache and the keys of the platform are checked at different places.
So an application which wrote both the wrong way may need two restarts: one for the platform's keys,
one for these two.

**Where it is referred to:** the javadoc of the two fields and of `validate()` in
`HazelcastElectionCacheProperties`, the javadoc of the two methods in the Quarkus mapping
`VanillaBpElectionCacheProperties`, the startup check in `HazelcastElectionCacheProducer`, and the section "A time is written as an ISO-8601 duration" in
`README.md`.
