'use strict';

const { createRequire } = require('node:module');
const path = require('node:path');
const ts = createRequire(path.resolve(__dirname, '../tools/editor/package.json'))('typescript');
const bindingOperators = [
  ts.SyntaxKind.EqualsToken, ts.SyntaxKind.QuestionQuestionEqualsToken,
  ts.SyntaxKind.BarBarEqualsToken, ts.SyntaxKind.AmpersandAmpersandEqualsToken,
];

/**
 * @sps js-inventory.bindings
 * @what Flatten a parameter binding pattern in source order, using local names for aliases.
 * @params binding - Identifier, object pattern or array pattern from a parameter.
 * @sideEffects none
 * @returns Bound names, skipping array holes.
 */
function bindingNames(binding) {
  if (ts.isIdentifier(binding)) return [binding.text];
  return binding.elements.flatMap(element => ts.isOmittedExpression(element) ? [] : bindingNames(element.name));
}

/**
 * @sps js-inventory.assignment
 * @what Find bindings for function, class and object expressions, including simple and logical assignments.
 * @params node - Expression in a syntax tree with parent links.
 * @sideEffects none
 * @returns The binding name and source span, or undefined without a direct binding.
 */
function assignment(node) {
  let parent = node.parent;
  while (ts.isParenthesizedExpression(parent) || ts.isAsExpression(parent) || ts.isSatisfiesExpression(parent)
      || ts.isNonNullExpression(parent) || ts.isTypeAssertionExpression(parent)) {
    node = parent;
    parent = node.parent;
  }
  if (ts.isVariableDeclaration(parent) || ts.isPropertyDeclaration(parent) || ts.isPropertyAssignment(parent)) {
    const list = parent.parent;
    const first = ts.isVariableDeclarationList(list) && list.declarations[0] === parent;
    const start = first && ts.isVariableStatement(list.parent) ? list.parent : parent;
    return { name: parent.name.getText(), start: start.getStart(), end: parent.end };
  }
  if (ts.isBinaryExpression(parent) && parent.right === node && bindingOperators.includes(parent.operatorToken.kind)) {
    return { name: parent.left.getText(), start: parent.getStart(), end: parent.end };
  }
  if (ts.isExportAssignment(parent)) {
    return { name: 'default', start: parent.getStart(), end: parent.end };
  }
}

/**
 * @sps js-inventory.value-return
 * @what Search a body for a return expression without entering nested functions.
 * @params node - Current node of the body.
 * @sideEffects none
 * @returns Whether a return statement supplies an expression.
 */
function hasValueReturn(node) {
  if (ts.isFunctionLike(node)) return false;
  if (ts.isReturnStatement(node)) return !!node.expression;
  return !!ts.forEachChild(node, hasValueReturn);
}

/**
 * @sps js-inventory.returns
 * @what Classify the return contract from the declaration and its own body without type resolution.
 * @params node - Function-like declaration or expression.
 * @sideEffects none
 * @returns Whether the declaration structurally requires an SPS return description.
 */
function returnsValue(node) {
  if (ts.isConstructorDeclaration(node) || ts.isSetAccessor(node)) return false;
  if (node.type) return ![ts.SyntaxKind.VoidKeyword, ts.SyntaxKind.NeverKeyword].includes(node.type.kind);
  if (node.asteriskToken || ts.isGetAccessor(node) || node.modifiers?.some(m => m.kind === ts.SyntaxKind.AsyncKeyword)) return true;
  if (!node.body) return false;
  return ts.isBlock(node.body) ? hasValueReturn(node.body) : !ts.isVoidExpression(node.body);
}

/**
 * @sps js-inventory.parse
 * @what Index named JavaScript and TypeScript callables with their lexical owners and declaration spans.
 * @params file - Source path whose extension selects the parsing mode, including JSX and TSX.
 * @params source - Source text to parse without evaluating it.
 * @sideEffects none
 * @returns Callable records in syntax tree order, using zero-based UTF-16 offsets and exclusive ends.
 * @throws SyntaxError - The parser reports a syntax error in the source.
 */
function parseJavaScript(file, source) {
  const tree = ts.createSourceFile(file, source, ts.ScriptTarget.Latest, true);
  const error = tree.parseDiagnostics[0];
  if (error) {
    const { line } = tree.getLineAndCharacterOfPosition(error.start);
    throw new SyntaxError(`${file}:${line + 1}: ${ts.flattenDiagnosticMessageText(error.messageText, '\n')}`);
  }
  const entries = [];

  /**
   * @sps js-inventory.visit
   * @what Collect a declaration or binding and qualify its descendants with the current scope.
   * @params node - Syntax node to inspect.
   * @params owner - Enclosing name prefix including its trailing dot, or an empty string at the root.
   * @sideEffects Appends callable records to the parse result.
   */
  function visit(node, owner) {
    if (ts.isFunctionLike(node) && !ts.isFunctionTypeNode(node) && !ts.isConstructorTypeNode(node)) {
      const binding = ts.isArrowFunction(node) || ts.isFunctionExpression(node) ? assignment(node) : undefined;
      let name = binding?.name ?? node.name?.getText();
      if (ts.isConstructorDeclaration(node)) name = 'constructor';
      if (ts.isFunctionDeclaration(node) && !name) name = 'default';
      if (ts.isCallSignatureDeclaration(node)) name = '[call]';
      if (ts.isConstructSignatureDeclaration(node)) name = '[new]';
      if (ts.isGetAccessor(node)) name = 'get ' + name;
      if (ts.isSetAccessor(node)) name = 'set ' + name;
      if (name) {
        entries.push({
          name: owner + name,
          start: binding?.start ?? node.getStart(),
          end: binding?.end ?? node.end,
          params: node.parameters.flatMap((parameter, i) => {
            const names = bindingNames(parameter.name);
            return names.length ? names : ['arg' + (i + 1)];
          }),
          returns: returnsValue(node),
          throws: [],
        });
        owner += name + '.';
      }
    } else if (ts.isClassLike(node) || ts.isInterfaceDeclaration(node) || ts.isTypeAliasDeclaration(node)
        || ts.isObjectLiteralExpression(node) || ts.isModuleDeclaration(node)) {
      const name = node.name?.getText() ?? assignment(node)?.name;
      if (name) owner += name + '.';
    }
    ts.forEachChild(node, child => visit(child, owner));
  }

  visit(tree, '');
  return entries;
}

module.exports = { parseJavaScript };
