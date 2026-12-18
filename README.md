## Repository Status

This repository is currently under development and structuring. Its contents and documentation are incomplete and may change as the project evolves.

## Version Naming Scheme
RecEx uses a four-part version number in the following format:

`RUNTIME.MAJOR.MINOR.PATCH`

- **RUNTIME** – Target language runtime version.
- **MAJOR** – Major RecEx version, indicating breaking changes.
- **MINOR** – Minor RecEx version, indicating new features or functionality.
- **PATCH** – Patch version, indicating bug fixes and other minor corrections.

The runtime version comes first to distinguish builds targeting different language runtimes. The remaining three components follow standard semantic versioning conventions.

## Installation and Documentation
For installation instructions and documentation, see the [supported languages and runtimes](langs/docs.md).

## Workflow Files (`.wf`)
Workflow files (`.wf`) are Python scripts that use a separate file extension to distinguish them from regular Python source files. They are used for repository automation and other supporting tasks rather than being part of the RecEx library itself. Despite the different extension, they follow standard Python syntax and can be edited with normal Python tooling.

