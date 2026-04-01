#!/usr/bin/env python3
from __future__ import annotations

import os
import re
import shutil
import subprocess
import sys
import xml.etree.ElementTree as ET
from dataclasses import dataclass, field
from pathlib import Path


NS = {"m": "http://maven.apache.org/POM/4.0.0"}
PROP_RE = re.compile(r"\$\{([^}]+)\}")
VERSION_PART_RE = re.compile(r"(\d+|[A-Za-z]+)")


@dataclass(frozen=True)
class Coord:
    group_id: str
    artifact_id: str
    version: str


@dataclass
class Dependency:
    group_id: str
    artifact_id: str
    version: str | None
    scope: str
    dep_type: str
    optional: bool
    exclusions: set[tuple[str, str]] = field(default_factory=set)


@dataclass
class PomModel:
    path: Path
    group_id: str
    artifact_id: str
    version: str
    packaging: str
    parent: Coord | None
    properties: dict[str, str]
    dependency_management: list[Dependency]
    dependencies: list[Dependency]


@dataclass
class EffectivePom:
    model: PomModel
    properties: dict[str, str]
    dependency_management: dict[tuple[str, str], Dependency]


class Resolver:
    def __init__(self, repo_root: Path):
        self.repo_root = repo_root
        self.raw_cache: dict[Path, PomModel] = {}
        self.effective_cache: dict[Path, EffectivePom] = {}
        self.runtime_jars: list[Path] = []
        self.runtime_seen: set[tuple[str, str]] = set()

    def load_raw_model(self, pom_path: Path) -> PomModel:
        pom_path = pom_path.resolve()
        if pom_path in self.raw_cache:
            return self.raw_cache[pom_path]

        root = ET.parse(pom_path).getroot()

        def text(path: str, node: ET.Element | None = None) -> str | None:
            base = root if node is None else node
            found = base.find(path, NS)
            if found is None or found.text is None:
                return None
            return found.text.strip()

        parent_node = root.find("m:parent", NS)
        parent = None
        if parent_node is not None:
            parent = Coord(
                group_id=text("m:groupId", parent_node) or "",
                artifact_id=text("m:artifactId", parent_node) or "",
                version=text("m:version", parent_node) or "",
            )

        group_id = text("m:groupId") or (parent.group_id if parent else "")
        artifact_id = text("m:artifactId") or ""
        version = text("m:version") or (parent.version if parent else "")
        packaging = text("m:packaging") or "jar"

        properties: dict[str, str] = {}
        props_node = root.find("m:properties", NS)
        if props_node is not None:
            for child in props_node:
                tag = child.tag.split("}", 1)[-1]
                properties[tag] = (child.text or "").strip()

        dep_mgmt = self._parse_dependencies(root.find("m:dependencyManagement/m:dependencies", NS))
        deps = self._parse_dependencies(root.find("m:dependencies", NS))

        model = PomModel(
            path=pom_path,
            group_id=group_id,
            artifact_id=artifact_id,
            version=version,
            packaging=packaging,
            parent=parent,
            properties=properties,
            dependency_management=dep_mgmt,
            dependencies=deps,
        )
        self.raw_cache[pom_path] = model
        return model

    def _parse_dependencies(self, deps_node: ET.Element | None) -> list[Dependency]:
        if deps_node is None:
            return []
        out: list[Dependency] = []
        for dep_node in deps_node.findall("m:dependency", NS):
            exclusions: set[tuple[str, str]] = set()
            for ex in dep_node.findall("m:exclusions/m:exclusion", NS):
                gid = ex.findtext("m:groupId", namespaces=NS)
                aid = ex.findtext("m:artifactId", namespaces=NS)
                if gid and aid:
                    exclusions.add((gid.strip(), aid.strip()))
            out.append(
                Dependency(
                    group_id=(dep_node.findtext("m:groupId", namespaces=NS) or "").strip(),
                    artifact_id=(dep_node.findtext("m:artifactId", namespaces=NS) or "").strip(),
                    version=(dep_node.findtext("m:version", namespaces=NS) or "").strip() or None,
                    scope=(dep_node.findtext("m:scope", namespaces=NS) or "compile").strip(),
                    dep_type=(dep_node.findtext("m:type", namespaces=NS) or "jar").strip(),
                    optional=((dep_node.findtext("m:optional", namespaces=NS) or "false").strip().lower() == "true"),
                    exclusions=exclusions,
                )
            )
        return out

    def make_effective(self, pom_path: Path) -> EffectivePom:
        pom_path = pom_path.resolve()
        if pom_path in self.effective_cache:
            return self.effective_cache[pom_path]

        model = self.load_raw_model(pom_path)
        parent_effective = None
        if model.parent is not None:
            parent_effective = self.make_effective(self.pom_path(model.parent.group_id, model.parent.artifact_id, model.parent.version))

        properties = dict(parent_effective.properties if parent_effective else {})
        properties.update(
            {
                "project.groupId": model.group_id,
                "project.artifactId": model.artifact_id,
                "project.version": model.version,
                "pom.groupId": model.group_id,
                "pom.artifactId": model.artifact_id,
                "pom.version": model.version,
            }
        )
        if model.parent is not None:
            properties["project.parent.groupId"] = model.parent.group_id
            properties["project.parent.artifactId"] = model.parent.artifact_id
            properties["project.parent.version"] = model.parent.version
            properties["parent.groupId"] = model.parent.group_id
            properties["parent.artifactId"] = model.parent.artifact_id
            properties["parent.version"] = model.parent.version

        for key, value in model.properties.items():
            properties[key] = self.expand(value, properties)
        properties["project.groupId"] = self.expand(model.group_id, properties)
        properties["project.artifactId"] = self.expand(model.artifact_id, properties)
        properties["project.version"] = self.expand(model.version, properties)
        properties["pom.groupId"] = properties["project.groupId"]
        properties["pom.artifactId"] = properties["project.artifactId"]
        properties["pom.version"] = properties["project.version"]

        dep_mgmt = dict(parent_effective.dependency_management if parent_effective else {})
        for dep in model.dependency_management:
            resolved = self.resolve_dependency(dep, properties, dep_mgmt)
            if resolved.scope == "import" and resolved.dep_type == "pom":
                imported = self.make_effective(self.pom_path(resolved.group_id, resolved.artifact_id, resolved.version or ""))
                dep_mgmt.update(imported.dependency_management)
            else:
                dep_mgmt[(resolved.group_id, resolved.artifact_id)] = resolved

        effective = EffectivePom(model=model, properties=properties, dependency_management=dep_mgmt)
        self.effective_cache[pom_path] = effective
        return effective

    def resolve_dependency(
        self,
        dep: Dependency,
        properties: dict[str, str],
        dep_mgmt: dict[tuple[str, str], Dependency],
    ) -> Dependency:
        group_id = self.expand(dep.group_id, properties)
        artifact_id = self.expand(dep.artifact_id, properties)
        version = self.expand(dep.version, properties) if dep.version else None
        scope = self.expand(dep.scope, properties) if dep.scope else "compile"
        dep_type = self.expand(dep.dep_type, properties) if dep.dep_type else "jar"

        managed = dep_mgmt.get((group_id, artifact_id))
        if version is None and managed is not None:
            version = managed.version

        if version:
            version = self.resolve_available_version(group_id, artifact_id, version, dep_type)

        return Dependency(
            group_id=group_id,
            artifact_id=artifact_id,
            version=version,
            scope=scope,
            dep_type=dep_type,
            optional=dep.optional,
            exclusions=set(dep.exclusions),
        )

    def expand(self, value: str | None, properties: dict[str, str]) -> str:
        if value is None:
            return ""
        current = value
        for _ in range(10):
            updated = PROP_RE.sub(lambda m: properties.get(m.group(1), os.environ.get(m.group(1), m.group(0))), current)
            if updated == current:
                return updated
            current = updated
        return current

    def pom_path(self, group_id: str, artifact_id: str, version: str) -> Path:
        return self.repo_root / Path(group_id.replace(".", "/")) / artifact_id / version / f"{artifact_id}-{version}.pom"

    def jar_path(self, group_id: str, artifact_id: str, version: str) -> Path:
        return self.repo_root / Path(group_id.replace(".", "/")) / artifact_id / version / f"{artifact_id}-{version}.jar"

    def resolve_available_version(self, group_id: str, artifact_id: str, version: str, dep_type: str) -> str:
        artifact_root = self.repo_root / Path(group_id.replace(".", "/")) / artifact_id
        if not artifact_root.exists():
            return version

        if dep_type == "pom":
            wanted = self.pom_path(group_id, artifact_id, version)
        else:
            wanted = self.jar_path(group_id, artifact_id, version)
        if wanted.exists():
            return version

        available = [child.name for child in artifact_root.iterdir() if child.is_dir()]
        if not available:
            return version

        compatible = [candidate for candidate in available if candidate.split(".", 1)[0] == version.split(".", 1)[0]]
        pool = compatible or available
        return sorted(pool, key=self.version_key)[-1]

    def version_key(self, version: str) -> tuple:
        parts = []
        for token in VERSION_PART_RE.findall(version.replace(".", "-")):
            if token.isdigit():
                parts.append((0, int(token)))
            else:
                parts.append((1, token.upper()))
        return tuple(parts)

    def collect_runtime_jars(self, pom_path: Path) -> list[Path]:
        effective = self.make_effective(pom_path)
        self._walk_dependencies(effective, inherited_scope="compile", inherited_exclusions=set())
        return self.runtime_jars

    def _walk_dependencies(
        self,
        effective: EffectivePom,
        inherited_scope: str,
        inherited_exclusions: set[tuple[str, str]],
    ) -> None:
        for dep in effective.model.dependencies:
            resolved = self.resolve_dependency(dep, effective.properties, effective.dependency_management)
            key = (resolved.group_id, resolved.artifact_id)
            if key in inherited_exclusions or key in dep.exclusions:
                continue
            if resolved.optional:
                continue
            if resolved.scope in {"test", "provided", "system", "import"}:
                continue
            if resolved.version is None:
                raise RuntimeError(f"Unresolved version for {resolved.group_id}:{resolved.artifact_id}")

            child_exclusions = set(inherited_exclusions) | set(resolved.exclusions)
            if resolved.dep_type == "pom":
                child_effective = self.make_effective(self.pom_path(resolved.group_id, resolved.artifact_id, resolved.version))
                self._walk_dependencies(child_effective, inherited_scope=resolved.scope, inherited_exclusions=child_exclusions)
                continue

            if resolved.dep_type != "jar":
                continue

            if key not in self.runtime_seen:
                jar = self.jar_path(resolved.group_id, resolved.artifact_id, resolved.version)
                if not jar.exists():
                    raise RuntimeError(f"Missing jar in local Maven repo: {jar}")
                self.runtime_seen.add(key)
                self.runtime_jars.append(jar)

            child_pom = self.pom_path(resolved.group_id, resolved.artifact_id, resolved.version)
            if child_pom.exists():
                child_effective = self.make_effective(child_pom)
                self._walk_dependencies(child_effective, inherited_scope=resolved.scope, inherited_exclusions=child_exclusions)


def sync_resources(project_root: Path, target_classes: Path) -> None:
    resources_dir = project_root / "src" / "main" / "resources"
    if not resources_dir.exists():
        return
    for source in resources_dir.rglob("*"):
        if source.is_dir():
            continue
        relative = source.relative_to(resources_dir)
        destination = target_classes / relative
        destination.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(source, destination)


def compile_sources(project_root: Path, classpath: str) -> None:
    src_dir = project_root / "src" / "main" / "java"
    sources = sorted(src_dir.rglob("*.java"))
    if not sources:
        return

    target_classes = project_root / "target" / "classes"
    target_classes.mkdir(parents=True, exist_ok=True)
    sync_resources(project_root, target_classes)

    cmd = [
        "javac",
        "-parameters",
        "--release",
        "17",
        "-cp",
        classpath,
        "-d",
        str(target_classes),
    ] + [str(source) for source in sources]
    subprocess.run(cmd, check=True, cwd=project_root)


def launch_app(project_root: Path, classpath: str) -> int:
    main_class = "com.example.mcpserver.McpServerApplication"
    cmd = ["java", "-cp", classpath, main_class]
    return subprocess.call(cmd, cwd=project_root)


def main() -> int:
    project_root = Path(__file__).resolve().parent.parent
    repo_root = Path.home() / ".m2" / "repository"
    pom_path = project_root / "pom.xml"

    resolver = Resolver(repo_root)
    jars = resolver.collect_runtime_jars(pom_path)
    target_classes = project_root / "target" / "classes"
    classpath = os.pathsep.join([str(target_classes)] + [str(jar) for jar in jars])

    compile_sources(project_root, classpath)
    return launch_app(project_root, classpath)


if __name__ == "__main__":
    try:
        sys.exit(main())
    except subprocess.CalledProcessError as exc:
        sys.exit(exc.returncode)
    except Exception as exc:  # pragma: no cover
        print(f"run_local.py failed: {exc}", file=sys.stderr)
        sys.exit(1)
