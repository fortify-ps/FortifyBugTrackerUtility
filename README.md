# FortifyBugTrackerUtility

Disclaimer
====
THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY 
KIND, EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE 
WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR 
PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE 
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, 
DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION OF 
CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN 
CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER 
DEALINGS IN THE SOFTWARE.

Introduction
====
The Maven projects in this repository make up a utility for submitting vulnerabilities from Fortify on Demand (FoD) 
and Fortify Software Security Center (SSC) to bug trackers and other external systems. The following table
lists the currently supported functionalities.

| Target System | From FoD | From SSC | Grouping | State Management | Remarks |
| ------------- | -------- | -------- |--------- | ---------------- | ------- |
| RSA Archer    | Yes      | Yes      | No       | No               | Currently only supports text and value list field types |
| CSV File      | Yes      | Yes      | No       | No               | By default, a separate output file is written for each application version/release. All relevant vulnerabilities are exported on each run, overwriting any existing files |
| Atlassian Jira | Yes     | Yes      | Yes      | Yes              | |
| ALM Octane     | Yes     | Yes      | Yes      | Yes              | |
| Azure DevOps  | Yes     | Yes      | Yes      | Yes              | Additional state transitions may need to be configured |
| SSC Bug Trackers | No    | Yes      | Yes      | Performed by SSC | Sample configuration for SSC Jira bug tracker included, other SSC bug trackers require corresponding configuration files to be added |

For more information about configuring and running the utility, please see the documentation included with the [binary distribution](https://github.com/fortify-ps/FortifyBugTrackerUtility/releases).

Note that this utility provides functionality that is similar to the bug tracker integrations
provided with FoD and SSC, however it takes a different approach than these product-provided 
integrations (with various advantages and disadvantages as described in the documentation).
This is a stand-alone utility that can be invoked manually from the command line, or automatically 
from for example build jobs or as a scheduled task. In particular, note that the utility jar file 
cannot be loaded as a bug tracker plugin in either FoD or SSC.


Building from source
====

Prerequisites
----

### Tools
In order to retrieve the source code and build the project, you will need to have the following tools installed:

* Git client
* JDK 17 or newer, with `JAVA_HOME` pointing to the JDK installation

A separate Maven installation is not required. The checked-in Maven Wrapper downloads
and verifies the pinned Maven distribution on first use and reuses it on subsequent
runs. The version and SHA-256 checksum are configured in
[`.mvn/wrapper/maven-wrapper.properties`](.mvn/wrapper/maven-wrapper.properties).
The first build requires network access to download Maven and dependencies.

Use `./mvnw` on Linux/macOS, or `mvnw.cmd` on Windows, for the commands below.
On Linux/macOS, the wrapper needs a POSIX shell, `curl` or `wget`, `unzip` (or the JDK's
`jar` command), and `sha256sum` or `shasum`. On Windows, it uses PowerShell.

### Fortify Client API dependencies
The Fortify Client API version is selected by the
`com.fortify.client.api:fortify-client-api-bom` dependency in the root [pom.xml](pom.xml).
Released versions are downloaded automatically from Maven Central; a separate
checkout or build of Fortify Client API is not needed, including when building this
project's own `-SNAPSHOT` version.

Only if you intentionally change the Client API dependency to an unpublished
`-SNAPSHOT` version will you need to build and install that matching version locally.
Follow the build instructions in the
[Fortify Client API repository](https://github.com/fortify/fortify-client-api) rather
than assuming its latest development version is compatible with this project.
  
Building the project
----
Once all prerequisites have been met, you can use the following commands to build this project:

* `git clone https://github.com/fortify-ps/FortifyBugTrackerUtility.git`
* `cd FortifyBugTrackerUtility`
* `git checkout [branch or tag that you want to build]`
* `./mvnw clean package`

Once completed, build output like executable JAR file, sample configuration files, and the 
binary distribution zip file, can be found in the bugtracker/target directory.

Releasing
----
Releases are not driven by release-please or Conventional Commit messages. The Maven
Release Plugin manages version changes and Git tags; publishing the GitHub Release
is a separate, manual step.

1. Merge the changes to release into `master`, then start from a clean, up-to-date
   `master` checkout. Ensure Git authentication permits pushing commits and tags.
2. Choose the release version, tag, and next development version. For example, to
   release `4.15` and continue development as `4.16-SNAPSHOT`, run:

   ```sh
   ./mvnw release:prepare \
     -DautoVersionSubmodules=true \
     -DreleaseVersion=4.15 \
     -DdevelopmentVersion=4.16-SNAPSHOT \
     -Dtag=4.15
   ```

   On Windows, use `mvnw.cmd` and put the arguments on one line. Adjust the example
   versions for each release. Existing tags use the version without a `v` prefix.

   This validates the build, commits the release versions, creates the release tag,
   and commits the next development versions. **By default, the plugin pushes the
   commits and tag to the configured Git remote.**
3. Build the tagged release using either approach:

   **Local Maven release build:** From the same checkout where you ran
   `release:prepare`, run:

   ```sh
   ./mvnw release:perform
   ```

   This checks out the release tag into `target/checkout` and runs the Maven
   `deploy` lifecycle there. The distribution ZIP is generated at
   `target/checkout/bugtracker/target/FortifyBugTrackerUtility-<version>-dist.zip`.
   The configured Maven deployment repository is a local file repository, not
   Maven Central. This command does not create or publish a GitHub Release.

   **Tagged CI build (alternative):** Wait for the
   [Build package workflow](.github/workflows/build.yml) triggered by the
   **release tag** to succeed. The workflow runs on all pushes, including tags,
   and uploads the distribution ZIP in its `build-artifacts` artifact. Download
   that artifact and extract `FortifyBugTrackerUtility-<version>-dist.zip`.
   `release:perform` is not required for this route. Do not use the subsequent
   `master` build, which contains the next snapshot version.
4. Create a [GitHub Release](https://github.com/fortify-ps/FortifyBugTrackerUtility/releases/new)
   using the existing release tag, add release notes (including changed runtime
   requirements), and attach the release-version distribution ZIP. Publish the release.
5. After successful publication, `./mvnw release:clean` removes any remaining local
   Maven release preparation files.

Fortify scanning
----
The [FoD workflow](.github/workflows/fod_scan.yml) runs on pushes to `master` and can also
be started manually. It uses `fortify/github-action@v3` directly, with SAST, SCA and
Aviator auditing enabled on `https://ams.fortify.com/`, and publishes results to GitHub
code scanning.

The workflow bootstraps Maven through `./mvnw`, obtains its installation directory
using `help:evaluate -Dexpression=maven.home`, and adds that installation's `bin`
directory to `PATH`. ScanCentral detects Maven from `pom.xml` without a `-bt` option,
but invokes `mvn`, not `mvnw` (verified with ScanCentral Client 26.4.0).
This exposes the wrapper-downloaded `bin/mvn`, so no alias, symlink or separate Maven
installation is needed. Scanning uses the same pinned Maven version as local and CI
builds.

Configure the `OSS_FOD_TENANT`, `OSS_FOD_USER` and `OSS_FOD_PAT` GitHub Actions secrets
with a tenant, user and personal access token authorized to create/configure releases
and run scans. SCA and Aviator require the corresponding tenant entitlements.
The FoD application/release defaults to `<GitHub organization>/<repository>:<branch>`.
The former `OSS_FOD_RELEASE_ID`, `OSS_FOD_API_URL` and `OSS_FOD_BASE_URL` secrets are
no longer used.

# Licensing

See [LICENSE.TXT](LICENSE.TXT)

