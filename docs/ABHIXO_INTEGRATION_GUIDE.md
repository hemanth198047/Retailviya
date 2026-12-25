# Abhixo integration: draft contract
**Status: not implemented. Abhixo's repository has not been inspected.**

Proposed ownership: Retailviya owns product content, images, category and price; stock and orders stay undecided
until Abhixo's inventory model is known (one system must own stock, to avoid sync loops).

Proposed first step: Abhixo pulls changed products with a per-tenant API key, keyed by Retailviya product id, with an
explicit `published` flag so removals propagate. Interim option: `export/products.csv`.

Needed from the owner: access to the Abhixo repository, and which system owns stock.
